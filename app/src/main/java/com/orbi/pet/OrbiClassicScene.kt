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

/**
 * Lightweight, zero-clutter, 100% procedural 3D-style floating sphere preset ("Orbi Classic").
 *
 * Guarantees:
 * - Zero PNG/WebP/bitmap assets & zero per-frame allocations (safe for Android 10/11 mid-range & 8–17+).
 * - Zero text, zero clocks, zero floating buttons, zero pop-ups, zero temple/animal forms.
 * - Zero audio calls (home-screen wallpaper stays strictly silent).
 * - Smooth 24-hour sky gradient + automatic sleep/wake/evening routine.
 * - Subtle 5–10s idle expression shifts plus periodic chai/coffee sipping & food/munching moods.
 * - Tap/drag anywhere for smooth gaze & spherical face parallax; direct tap on sphere for instant reaction.
 */
class OrbiClassicScene {

    private enum class Mood {
        NEUTRAL,
        HAPPY,
        CURIOUS,
        YAWN,
        WINK,
        SURPRISED,
        LOVE,
        CHAI_SIP,
        FOOD_MUNCH
    }

    private class Sparkle {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var life = 0f
        var decay = 1.6f
        var size = 8f
        var rot = 0f
        var rotSpeed = 0f
        var color = 0xFFFFF3B0.toInt()
    }

    private class Ripple {
        var active = false
        var x = 0f
        var y = 0f
        var life = 0f
        var startR = 14f
        var endR = 90f
        var color = 0x88FFF6CC.toInt()
    }

    // Config synced from OrbiConfig (all optional, calm defaults)
    @Volatile private var sleepHour = 23
    @Volatile private var wakeHour = 6
    @Volatile private var sizeScale = 1.0f
    @Volatile private var posY = 0.50f
    @Volatile private var skin = "natural"

    // Screen & sphere geometry
    private var widthPx = 0f
    private var heightPx = 0f
    private var sphereX = 0f
    private var sphereY = 0f
    private var sphereR = 130f

    // Gaze & smooth spherical parallax
    private var lookX = 0f
    private var lookY = 0f
    private var targetLookX = 0f
    private var targetLookY = 0f
    private var lookHoldTimer = 0f
    private var tiltDeg = 0f
    private var targetTiltDeg = 0f

    // Direct tap physics & bounce
    private var hopY = 0f
    private var hopVy = 0f
    private var squashX = 1f
    private var squashY = 1f
    private var spinTimer = 0f
    private val spinDuration = 0.62f
    private var pettingEnergy = 0f
    private var blushBoost = 0f
    private var glowBoost = 0f

    // Expressions & natural idle cadence (5–10s)
    private var mood = Mood.NEUTRAL
    private var moodTimer = 0f
    private var expressionTimer = 6.2f
    private var lifestyleCooldown = 28f
    private var blinkTimer = 3.1f
    private var blinkProgress = 0f // 0 = open, 1 = fully closed
    private var isBlinking = false
    private var wakeStretchTimer = 0f
    private var sleepOverrideTimer = 0f // Only via manual preview Sleep button
    private var wakeOverrideTimer = 0f  // Temporary gentle wake when tapped during night

    // Routine state (updated gently every 15s, no per-frame Calendar allocs)
    private var routineCheckTimer = 0f
    private var minuteOfDay = 720
    private var sleeping = false
    private var isMorningWake = false
    private var isEveningWindDown = false
    private var wasSleeping = false

    // Interaction state
    private var isPointerDown = false
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var lastTapMs = 0L
    private var lastActivityElapsedMs = 0L

    // Subtle procedural ambience particles (zero text, zero emojis!)
    private val rng = Random(SystemClock.elapsedRealtime() xor 0x5A17E3L)
    private val sparkles = Array(18) { Sparkle() }
    private val ripples = Array(3) { Ripple() }

    // Pre-allocated Paints & geometry (ZERO allocations inside render)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val steamPath = Path()
    private val rect = RectF()

    // Cached gradients (only rebuilt when color bucket or dimensions change)
    private var cachedSkyH = -1f
    private var cachedSkyTop = 0
    private var cachedSkyMid = 0
    private var cachedSkyBot = 0
    private var cachedSkyShader: LinearGradient? = null

    private var cachedSphereR = -1f
    private var cachedSphereSkin = ""
    private var cachedSphereDimBucket = -1
    private var cachedSphereShader: RadialGradient? = null
    private var cachedAuraShader: RadialGradient? = null
    private var cachedRimShader: RadialGradient? = null
    private var cachedShadowShader: RadialGradient? = null
    private var cachedInnerHighlightShader: RadialGradient? = null
    private var cachedCupShader: LinearGradient? = null
    private var cachedSnackShader: RadialGradient? = null

    // Tiny pre-allocated soft sky bokeh positions (normalized, non-cluttering subtle depth)
    private val ambientStarsX = FloatArray(16) { rng.nextFloat() }
    private val ambientStarsY = FloatArray(16) { 0.08f + rng.nextFloat() * 0.72f }
    private val ambientStarsR = FloatArray(16) { 1.4f + rng.nextFloat() * 2.2f }
    private val ambientStarsP = FloatArray(16) { rng.nextFloat() * (2f * PI.toFloat()) }

    private data class PaletteColors(
        val coreTop: Int,
        val coreMid: Int,
        val coreEdge: Int,
        val aura: Int,
        val blush: Int,
        val ink: Int,
        val rim: Int
    )

    // Resolved once when skin changes
    private var curPalette = paletteFor("natural")

    private fun paletteFor(key: String): PaletteColors = when (key) {
        "peach" -> PaletteColors(
            coreTop = 0xFFFFE7D1.toInt(), coreMid = 0xFFFFB27D.toInt(), coreEdge = 0xFFD96D45.toInt(),
            aura = 0xFFFFB07A.toInt(), blush = 0xFFFF6F61.toInt(), ink = 0xFF3E2218.toInt(), rim = 0xFFFFF3E6.toInt()
        )
        "mint" -> PaletteColors(
            coreTop = 0xFFE3FFF4.toInt(), coreMid = 0xFF7BE3BF.toInt(), coreEdge = 0xFF28967B.toInt(),
            aura = 0xFF6EE7B7.toInt(), blush = 0xFFFF8CA1.toInt(), ink = 0xFF14352C.toInt(), rim = 0xFFECFFF8.toInt()
        )
        "cyan" -> PaletteColors(
            coreTop = 0xFFE4F8FF.toInt(), coreMid = 0xFF7AD6FF.toInt(), coreEdge = 0xFF2B7DC4.toInt(),
            aura = 0xFF7DD3FC.toInt(), blush = 0xFFFF8BA7.toInt(), ink = 0xFF132D47.toInt(), rim = 0xFFF0FBFF.toInt()
        )
        "lavender" -> PaletteColors(
            coreTop = 0xFFF5ECFF.toInt(), coreMid = 0xFFC8A5FF.toInt(), coreEdge = 0xFF754DC4.toInt(),
            aura = 0xFFC4B5FD.toInt(), blush = 0xFFFF8EB6.toInt(), ink = 0xFF261742.toInt(), rim = 0xFFFAF5FF.toInt()
        )
        "rose" -> PaletteColors(
            coreTop = 0xFFFFEBF1.toInt(), coreMid = 0xFFFF9DBB.toInt(), coreEdge = 0xFFD14F7A.toInt(),
            aura = 0xFFF9A8D4.toInt(), blush = 0xFFFF5E8E.toInt(), ink = 0xFF421629.toInt(), rim = 0xFFFFF5F8.toInt()
        )
        "midnight" -> PaletteColors(
            coreTop = 0xFFFFEAB0.toInt(), coreMid = 0xFFE5A445.toInt(), coreEdge = 0xFF8C4E19.toInt(),
            aura = 0xFFFBBF24.toInt(), blush = 0xFFFF7A6A.toInt(), ink = 0xFF311B09.toInt(), rim = 0xFFFFF4D6.toInt()
        )
        else -> PaletteColors( // "natural" / "gold" — signature warm emoji-reel golden amber 3D sphere
            coreTop = 0xFFFFF6B3.toInt(), coreMid = 0xFFFFCA3A.toInt(), coreEdge = 0xFFE07A12.toInt(),
            aura = 0xFFFFD15C.toInt(), blush = 0xFFFF7668.toInt(), ink = 0xFF3A2310.toInt(), rim = 0xFFFFFCE3.toInt()
        )
    }

    fun applyConfig(obj: JSONObject) {
        sleepHour = obj.optInt("sleepHour", 23).coerceIn(0, 23)
        wakeHour = obj.optInt("wakeHour", 6).coerceIn(0, 23)
        sizeScale = obj.optDouble("sizeScale", 1.0).toFloat().coerceIn(0.70f, 1.35f)
        posY = obj.optDouble("posY", 0.50).toFloat().coerceIn(0.36f, 0.66f)
        val newSkin = obj.optString("skin", "natural")
        if (newSkin != skin) {
            skin = newSkin
            curPalette = paletteFor(skin)
            cachedSphereSkin = ""
        }
        refreshClockRoutine()
    }

    fun onShown() {
        refreshClockRoutine()
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
    }

    fun frameIntervalMs(): Long {
        if (OrbiPerformanceProfile.isReducedMotion()) {
            return if (isActiveNow()) 33L else 250L
        }
        val tier = OrbiPerformanceProfile.currentTier()
        val active = isActiveNow()
        val calmSleep = sleeping && !active && mood != Mood.YAWN

        return when (tier) {
            OrbiPerformanceProfile.Tier.ECO -> when {
                calmSleep -> 100L  // ~10 FPS gentle breathing, ultra-cool
                active -> 16L      // silky ~60 FPS on touch/bounce
                else -> 33L        // smooth 30 FPS cool idle
            }
            OrbiPerformanceProfile.Tier.BALANCED -> when {
                calmSleep -> 90L   // ~11 FPS calm sleep
                active -> 0L       // full native VSync (60–120Hz!)
                else -> 14L        // locked silky 60Hz (avoids 15ms integer skip on 60Hz panels!)
            }
            OrbiPerformanceProfile.Tier.SMOOTH -> when {
                calmSleep -> 66L   // ~15 FPS
                active -> 0L       // native 60–120Hz VSync
                else -> 0L         // ultra-fluid native VSync
            }
        }
    }

    private fun isActiveNow(): Boolean {
        val recent = (SystemClock.elapsedRealtime() - lastActivityElapsedMs) < 2600L
        return isPointerDown || recent || spinTimer > 0f || abs(hopVy) > 3f ||
            abs(hopY) > 1.5f || mood == Mood.CHAI_SIP || mood == Mood.FOOD_MUNCH ||
            wakeStretchTimer > 0f || hasActiveFx()
    }

    private fun hasActiveFx(): Boolean {
        for (s in sparkles) if (s.active) return true
        for (r in ripples) if (r.active) return true
        return false
    }

    private fun refreshClockRoutine() {
        val cal = Calendar.getInstance()
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        minuteOfDay = h * 60 + m

        val scheduleSleep = if (sleepHour == wakeHour) {
            false
        } else if (sleepHour > wakeHour) {
            h >= sleepHour || h < wakeHour
        } else {
            h in sleepHour until wakeHour
        }

        val nextSleeping = sleepOverrideTimer > 0f || (scheduleSleep && wakeOverrideTimer <= 0f)
        if (wasSleeping && !nextSleeping) {
            wakeStretchTimer = 2.6f
            mood = Mood.YAWN
            moodTimer = 2.0f
            hopVy = -sphereR * 1.15f
        }
        wasSleeping = nextSleeping
        sleeping = nextSleeping

        val wakeStart = wakeHour * 60
        val sinceWake = (minuteOfDay - wakeStart + 1440) % 1440
        isMorningWake = !sleeping && sinceWake in 0..110

        val sleepStart = sleepHour * 60
        val toSleep = (sleepStart - minuteOfDay + 1440) % 1440
        isEveningWindDown = !sleeping && toSleep in 1..100
    }

    fun onPointerDown(x: Float, y: Float) {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        isPointerDown = true
        lastPointerX = x
        lastPointerY = y

        // Gaze smoothly turns toward any tap on screen
        lookAt(x, y, 2.2f)
        val horizNorm = ((x - sphereX) / max(120f, widthPx * 0.45f)).coerceIn(-1f, 1f)
        targetTiltDeg = horizNorm * 6.5f

        val hitDist = hypot(x - sphereX, y - (sphereY + hopY))
        val onSphere = hitDist <= sphereR * 1.15f

        // Gentle wake-up if tapped during sleep
        if (sleeping) {
            sleepOverrideTimer = 0f
            wakeOverrideTimer = if (onSphere) 35f else 18f
            refreshClockRoutine()
            mood = Mood.SURPRISED
            moodTimer = 1.6f
            hopVy = -sphereR * 1.3f
            squashX = 1.09f
            squashY = 0.92f
            glowBoost = 0.85f
            spawnRipple(sphereX, sphereY + hopY, sphereR * 0.72f, sphereR * 1.5f, 0x77FFE9A6)
            return
        }

        val now = SystemClock.elapsedRealtime()
        val isDouble = onSphere && (now - lastTapMs) < 330L
        lastTapMs = if (onSphere) now else 0L

        if (isDouble) {
            // Playful double-tap spin + bounce + tiny soft vector sparkles
            spinTimer = spinDuration
            hopVy = -sphereR * 2.5f
            squashX = 0.88f
            squashY = 1.14f
            mood = Mood.LOVE
            moodTimer = 2.4f
            blushBoost = 1f
            glowBoost = 1f
            spawnRipple(sphereX, sphereY + hopY, sphereR * 0.75f, sphereR * 1.75f, 0x99FFF0B0.toInt())
            spawnSparkles(sphereX, sphereY + hopY, 8, curPalette.rim)
        } else if (onSphere) {
            // Cute instant reaction when tapping the sphere directly
            val pick = when (rng.nextInt(5)) {
                0 -> Mood.HAPPY
                1 -> Mood.LOVE
                2 -> Mood.WINK
                3 -> Mood.SURPRISED
                else -> Mood.CURIOUS
            }
            mood = pick
            moodTimer = 2.3f
            hopVy = -sphereR * 1.75f
            squashX = 1.13f
            squashY = 0.88f
            blushBoost = if (pick == Mood.LOVE) 1f else 0.65f
            glowBoost = 0.9f
            spawnRipple(x, y, 12f, sphereR * 1.35f, 0x80FFFFFF.toInt())
            spawnSparkles(x, y, 5, if (pick == Mood.LOVE) curPalette.blush else curPalette.rim)
        } else {
            // Screen tap outside sphere: curious look + subtle friendly lean/ripple
            mood = if (rng.nextFloat() < 0.35f) Mood.HAPPY else Mood.CURIOUS
            moodTimer = 1.9f
            squashX = 1.04f
            squashY = 0.96f
            glowBoost = 0.35f
            spawnRipple(x, y, 8f, 54f, 0x55FFFFFF)
        }
    }

    fun onPointerMove(x: Float, y: Float) {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        lookAt(x, y, 1.5f)
        val horizNorm = ((x - sphereX) / max(120f, widthPx * 0.45f)).coerceIn(-1f, 1f)
        targetTiltDeg = horizNorm * 6.0f

        if (!isPointerDown) return
        val dist = hypot(x - lastPointerX, y - lastPointerY)
        val onSphere = hypot(x - sphereX, y - (sphereY + hopY)) <= sphereR * 1.25f
        if (onSphere && dist > 6f) {
            pettingEnergy += dist * 0.012f
            if (pettingEnergy > 1.0f) {
                pettingEnergy = 0f
                if (sleeping) {
                    sleepOverrideTimer = 0f
                    wakeOverrideTimer = 25f
                    refreshClockRoutine()
                }
                mood = Mood.LOVE
                moodTimer = 2.0f
                blushBoost = 1f
                glowBoost = 0.7f
                squashX = 1.06f
                squashY = 0.95f
                spawnSparkles(x, y - sphereR * 0.1f, 3, curPalette.blush)
            }
        }
        lastPointerX = x
        lastPointerY = y
    }

    fun onPointerUp() {
        isPointerDown = false
        targetTiltDeg = 0f
    }

    fun quickAction(action: String) {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        when (action) {
            "chai" -> {
                sleepOverrideTimer = 0f
                wakeOverrideTimer = 30f
                refreshClockRoutine()
                mood = Mood.CHAI_SIP
                moodTimer = 6.0f
                lifestyleCooldown = 26f
                glowBoost = 0.55f
            }
            "munch" -> {
                sleepOverrideTimer = 0f
                wakeOverrideTimer = 30f
                refreshClockRoutine()
                mood = Mood.FOOD_MUNCH
                moodTimer = 5.6f
                lifestyleCooldown = 26f
                blushBoost = 0.65f
                glowBoost = 0.55f
            }
            "sleep" -> {
                if (sleeping) {
                    sleepOverrideTimer = 0f
                    wakeOverrideTimer = 45f
                    refreshClockRoutine()
                    mood = Mood.HAPPY
                    moodTimer = 2.0f
                    hopVy = -sphereR * 1.25f
                } else {
                    sleepOverrideTimer = 28f
                    wakeOverrideTimer = 0f
                    refreshClockRoutine()
                    mood = Mood.NEUTRAL
                    moodTimer = 0f
                }
            }
            "flip", "bounce" -> {
                sleepOverrideTimer = 0f
                wakeOverrideTimer = 30f
                refreshClockRoutine()
                spinTimer = spinDuration
                hopVy = -sphereR * 2.35f
                squashX = 0.89f
                squashY = 1.13f
                mood = Mood.HAPPY
                moodTimer = 2.2f
                glowBoost = 0.95f
                spawnRipple(sphereX, sphereY + hopY, sphereR * 0.72f, sphereR * 1.65f, 0x88FFF0B0.toInt())
                spawnSparkles(sphereX, sphereY + hopY, 7, curPalette.rim)
            }
            "love" -> {
                sleepOverrideTimer = 0f
                wakeOverrideTimer = 30f
                refreshClockRoutine()
                mood = Mood.LOVE
                moodTimer = 2.8f
                blushBoost = 1f
                glowBoost = 0.8f
                hopVy = -sphereR * 1.35f
                spawnSparkles(sphereX, sphereY + hopY, 6, curPalette.blush)
            }
            else -> { // "happy"
                sleepOverrideTimer = 0f
                wakeOverrideTimer = 30f
                refreshClockRoutine()
                mood = Mood.HAPPY
                moodTimer = 2.4f
                hopVy = -sphereR * 1.6f
                squashX = 1.11f
                squashY = 0.90f
                glowBoost = 0.75f
                spawnSparkles(sphereX, sphereY + hopY, 5, curPalette.rim)
            }
        }
    }

    private fun lookAt(px: Float, py: Float, holdSec: Float) {
        val dx = (px - sphereX) / max(100f, widthPx * 0.42f)
        val dy = (py - (sphereY + hopY)) / max(100f, heightPx * 0.42f)
        targetLookX = dx.coerceIn(-1f, 1f)
        targetLookY = dy.coerceIn(-1f, 1f)
        lookHoldTimer = holdSec
    }

    private fun damp(cur: Float, target: Float, lambda: Float, dt: Float): Float =
        cur + (target - cur) * (1f - exp(-lambda * dt))

    private fun lerpColor(c0: Int, c1: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f)
        val r = (Color.red(c0) + (Color.red(c1) - Color.red(c0)) * k).toInt()
        val g = (Color.green(c0) + (Color.green(c1) - Color.green(c0)) * k).toInt()
        val b = (Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * k).toInt()
        return Color.rgb(r, g, b)
    }

    private fun spawnRipple(x: Float, y: Float, startR: Float, endR: Float, color: Int) {
        for (r in ripples) {
            if (!r.active) {
                r.active = true; r.x = x; r.y = y
                r.life = 1f; r.startR = startR; r.endR = endR; r.color = color
                return
            }
        }
        val r = ripples[0]
        r.active = true; r.x = x; r.y = y
        r.life = 1f; r.startR = startR; r.endR = endR; r.color = color
    }

    private fun spawnSparkles(x: Float, y: Float, count: Int, color: Int) {
        var added = 0
        for (s in sparkles) {
            if (!s.active) {
                val ang = -PI.toFloat() * 0.5f + (rng.nextFloat() - 0.5f) * 2.5f
                val spd = sphereR * (0.6f + rng.nextFloat() * 0.9f)
                s.active = true
                s.x = x + (rng.nextFloat() - 0.5f) * sphereR * 0.5f
                s.y = y + (rng.nextFloat() - 0.5f) * sphereR * 0.35f
                s.vx = cos(ang) * spd
                s.vy = sin(ang) * spd - sphereR * 0.25f
                s.life = 1f
                s.decay = 1.25f + rng.nextFloat() * 0.45f
                s.size = max(5f, sphereR * (0.045f + rng.nextFloat() * 0.032f))
                s.rot = rng.nextFloat() * 360f
                s.rotSpeed = (rng.nextFloat() - 0.5f) * 140f
                s.color = color
                added++
                if (added >= count) return
            }
        }
    }

    fun render(canvas: Canvas, W: Float, H: Float, t: Float, dt: Float) {
        if (W <= 0f || H <= 0f) return
        widthPx = W
        heightPx = H

        // Update time-of-day routine every 15s (zero per-frame Calendar allocs)
        routineCheckTimer -= dt
        if (routineCheckTimer <= 0f) {
            routineCheckTimer = 15f
            refreshClockRoutine()
        }
        if (sleepOverrideTimer > 0f) sleepOverrideTimer = max(0f, sleepOverrideTimer - dt)
        if (wakeOverrideTimer > 0f) wakeOverrideTimer = max(0f, wakeOverrideTimer - dt)
        if (wakeStretchTimer > 0f) wakeStretchTimer = max(0f, wakeStretchTimer - dt)
        if (moodTimer > 0f) {
            moodTimer -= dt
            if (moodTimer <= 0f) mood = Mood.NEUTRAL
        }

        // Smooth natural expression & lifestyle cycle (every 5–10s)
        if (!sleeping) {
            expressionTimer -= dt
            if (expressionTimer <= 0f) {
                expressionTimer = 5.0f + rng.nextFloat() * 5.0f
                if (mood == Mood.NEUTRAL) {
                    val h = minuteOfDay / 60
                    val chaiWindow = (h in 6..10) || (h in 16..19)
                    val lunchWindow = h in 12..14
                    lifestyleCooldown -= 7.5f
                    if (lifestyleCooldown <= 0f) {
                        val roll = rng.nextFloat()
                        when {
                            chaiWindow && roll < 0.62f -> {
                                mood = Mood.CHAI_SIP; moodTimer = 5.6f; lifestyleCooldown = 28f
                            }
                            lunchWindow && roll < 0.62f -> {
                                mood = Mood.FOOD_MUNCH; moodTimer = 5.2f; lifestyleCooldown = 28f
                            }
                            roll < 0.48f -> {
                                mood = Mood.CHAI_SIP; moodTimer = 5.0f; lifestyleCooldown = 34f
                            }
                            else -> {
                                mood = Mood.FOOD_MUNCH; moodTimer = 4.8f; lifestyleCooldown = 34f
                            }
                        }
                    } else {
                        val pick = when (rng.nextInt(100)) {
                            in 0..24 -> Mood.HAPPY
                            in 25..44 -> Mood.CURIOUS
                            in 45..60 -> Mood.WINK
                            in 61..74 -> if (isMorningWake || isEveningWindDown) Mood.YAWN else Mood.HAPPY
                            in 75..85 -> Mood.YAWN
                            in 86..93 -> Mood.SURPRISED
                            else -> Mood.LOVE
                        }
                        mood = pick
                        moodTimer = when (pick) {
                            Mood.YAWN -> 2.4f
                            Mood.CURIOUS -> 2.6f
                            else -> 2.1f
                        }
                        if (pick == Mood.CURIOUS) {
                            targetLookX = (rng.nextFloat() - 0.5f) * 1.1f
                            targetLookY = (rng.nextFloat() - 0.5f) * 0.6f
                            lookHoldTimer = 2.0f
                        }
                    }
                }
            }
        }

        // Smooth natural blink loop
        if (sleeping) {
            blinkProgress = damp(blinkProgress, 1f, 8f, dt)
            isBlinking = false
        } else {
            blinkTimer -= dt
            if (blinkTimer <= 0f) {
                isBlinking = !isBlinking
                blinkTimer = if (isBlinking) 0.14f else (2.8f + rng.nextFloat() * 3.4f)
            }
            val wantClose = if (isBlinking || mood == Mood.CHAI_SIP) 1f else 0f
            blinkProgress = damp(blinkProgress, wantClose, 18f, dt)
        }

        // Sphere placement & calm floating animation
        val shortSide = min(W, H)
        val isWide = W > H * 1.2f
        val targetR = (if (isWide) min(W * 0.22f, H * 0.30f) else shortSide * 0.285f) * sizeScale
        sphereR = damp(sphereR, targetR, 6f, dt)

        val breathSpeed = if (sleeping) 1.35f else if (isEveningWindDown) 1.75f else 2.15f
        val breath = sin(t * breathSpeed)
        val floatAmp = if (sleeping) sphereR * 0.032f else sphereR * 0.068f
        val idleDriftX = if (sleeping) 0f else sin(t * 0.65f) * sphereR * 0.035f

        sphereX = W * 0.5f + idleDriftX
        sphereY = H * posY + breath * floatAmp

        // Spring bounce physics for direct taps
        if (hopY < 0f || abs(hopVy) > 0.5f) {
            hopVy += sphereR * 9.8f * dt
            hopY += hopVy * dt
            if (hopY >= 0f) {
                if (hopVy > sphereR * 0.8f) {
                    squashX = 1.09f
                    squashY = 0.91f
                }
                hopY = 0f
                hopVy = 0f
            }
        }

        val stretchScale = if (wakeStretchTimer > 0f) {
            val s = sin((wakeStretchTimer / 2.6f) * PI.toFloat())
            1f + s * 0.06f
        } else 1f
        val munchSquash = if (mood == Mood.FOOD_MUNCH) sin(t * 11f) * 0.025f else 0f
        val breathSquash = breath * (if (sleeping) 0.026f else 0.014f)

        squashX = damp(squashX, 1f + breathSquash - munchSquash, 8.5f, dt)
        squashY = damp(squashY, (1f - breathSquash + munchSquash) * stretchScale, 8.5f, dt)

        val curiousTilt = if (mood == Mood.CURIOUS) 6.5f else if (mood == Mood.CHAI_SIP) -4f + sin(t * 1.8f) * 2.5f else 0f
        val desiredTilt = if (lookHoldTimer > 0f) targetTiltDeg + curiousTilt else curiousTilt + sin(t * 0.9f) * 1.5f
        tiltDeg = damp(tiltDeg, desiredTilt, 5.5f, dt)

        if (lookHoldTimer > 0f) {
            lookHoldTimer -= dt
        } else {
            val restLookX = if (mood == Mood.CHAI_SIP) 0.35f else if (mood == Mood.FOOD_MUNCH) -0.18f else 0f
            val restLookY = if (mood == Mood.CHAI_SIP) -0.12f else if (mood == Mood.FOOD_MUNCH) 0.14f else 0f
            targetLookX = damp(targetLookX, restLookX, 2.2f, dt)
            targetLookY = damp(targetLookY, restLookY, 2.2f, dt)
        }
        lookX = damp(lookX, targetLookX, 8.5f, dt)
        lookY = damp(lookY, targetLookY, 8.5f, dt)

        if (spinTimer > 0f) spinTimer = max(0f, spinTimer - dt)
        blushBoost = damp(blushBoost, if (mood == Mood.LOVE || mood == Mood.FOOD_MUNCH || mood == Mood.HAPPY) 0.65f else 0f, 3.8f, dt)
        glowBoost = damp(glowBoost, 0f, 2.6f, dt)

        // 1. Calm zero-clutter 24-hour gradient background
        drawTimeBackdrop(canvas, W, H, t)

        // 2. Soft ripples (tap feedback)
        drawRipples(canvas, dt)

        // 3. Soft floating ambient shadow ellipse underneath sphere
        ensureSphereShaders(sphereR)
        val drawY = sphereY + hopY
        val shadowY = sphereY + sphereR * 1.18f
        val shadowFactor = (1f - (abs(hopY) / (sphereR * 2.2f))).coerceIn(0.45f, 1f) * (0.94f + breath * 0.04f)
        canvas.save()
        canvas.translate(sphereX, shadowY)
        canvas.scale(shadowFactor, 0.24f * shadowFactor)
        fillPaint.shader = cachedShadowShader
        fillPaint.alpha = if (sleeping) 110 else 135
        canvas.drawCircle(0f, 0f, sphereR * 0.92f, fillPaint)
        fillPaint.shader = null
        fillPaint.alpha = 255
        canvas.restore()

        // 4. Soft glowing aura behind the sphere
        val auraScale = (1f + breath * 0.035f + glowBoost * 0.16f) * (if (sleeping) 0.86f else 1.0f)
        canvas.save()
        canvas.translate(sphereX, drawY)
        canvas.scale(auraScale, auraScale)
        fillPaint.shader = cachedAuraShader
        fillPaint.alpha = ((if (sleeping) 130 else 185) + glowBoost * 55f).toInt().coerceIn(0, 255)
        canvas.drawCircle(0f, 0f, sphereR * 1.72f, fillPaint)
        fillPaint.shader = null
        fillPaint.alpha = 255
        canvas.restore()

        // 5. Big clean floating 3D-style sphere + expressive face
        val spinAngle = if (spinTimer > 0f) {
            val p = 1f - (spinTimer / spinDuration)
            val eased = if (p < 0.5f) 2f * p * p else 1f - (-2f * p + 2f).let { it * it } / 2f
            eased * 360f
        } else 0f

        canvas.save()
        canvas.translate(sphereX, drawY)
        canvas.rotate(tiltDeg + spinAngle)
        canvas.scale(squashX, squashY)

        // Base 3D sphere shading
        fillPaint.shader = cachedSphereShader
        canvas.drawCircle(0f, 0f, sphereR, fillPaint)
        fillPaint.shader = null

        // Subtle lower-right cool rim reflection for crisp 3D depth
        fillPaint.shader = cachedRimShader
        fillPaint.alpha = if (sleeping) 90 else 145
        canvas.drawCircle(0f, 0f, sphereR * 0.99f, fillPaint)
        fillPaint.shader = null
        fillPaint.alpha = 255

        // Soft glossy upper-left specular dome highlight
        canvas.save()
        canvas.translate(-sphereR * 0.28f, -sphereR * 0.34f)
        canvas.rotate(-26f)
        rect.set(-sphereR * 0.34f, -sphereR * 0.16f, sphereR * 0.34f, sphereR * 0.16f)
        fillPaint.shader = cachedInnerHighlightShader
        fillPaint.alpha = if (sleeping) 95 else 155
        canvas.drawOval(rect, fillPaint)
        fillPaint.shader = null
        fillPaint.alpha = 255
        canvas.restore()

        // Subtle face layer shifts with lookX/lookY for authentic 3D spherical rotation!
        val faceShiftX = lookX * sphereR * 0.21f
        val faceShiftY = lookY * sphereR * 0.15f
        canvas.save()
        canvas.translate(faceShiftX, faceShiftY)
        drawFace(canvas, sphereR, t)
        canvas.restore()

        // Periodic minimal vector props (chai/coffee cup or snack — zero text/emojis!)
        if (!sleeping) {
            when (mood) {
                Mood.CHAI_SIP -> drawChaiCupProp(canvas, sphereR, t)
                Mood.FOOD_MUNCH -> drawMunchProp(canvas, sphereR, t)
                else -> Unit
            }
        }

        canvas.restore()

        // 6. Gentle vector sparkles from tap reactions
        drawSparkles(canvas, dt)
    }

    private fun drawTimeBackdrop(canvas: Canvas, W: Float, H: Float, t: Float) {
        val hFloat = (minuteOfDay / 60f) % 24f
        val (topCol, midCol, botCol, starAlpha) = resolveSkyPalette(hFloat)

        if (cachedSkyShader == null || cachedSkyH != H ||
            cachedSkyTop != topCol || cachedSkyMid != midCol || cachedSkyBot != botCol
        ) {
            cachedSkyH = H
            cachedSkyTop = topCol
            cachedSkyMid = midCol
            cachedSkyBot = botCol
            cachedSkyShader = LinearGradient(
                0f, 0f, 0f, H,
                intArrayOf(topCol, midCol, botCol),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        fillPaint.shader = cachedSkyShader
        canvas.drawRect(0f, 0f, W, H, fillPaint)
        fillPaint.shader = null

        // Subtle warm/cool ambient radial wash behind sphere center (adds calm depth without clutter)
        val nightDim = if (sleeping) 0.45f else 1f
        if (starAlpha > 0.02f) {
            val count = if (OrbiPerformanceProfile.isEco()) 9 else ambientStarsX.size
            for (i in 0 until count) {
                val tw = 0.55f + 0.45f * sin(t * 0.9f + ambientStarsP[i])
                val a = (starAlpha * tw * 135f * nightDim).toInt().coerceIn(0, 145)
                if (a <= 4) continue
                fillPaint.color = Color.argb(a, 240, 246, 255)
                canvas.drawCircle(ambientStarsX[i] * W, ambientStarsY[i] * H, ambientStarsR[i], fillPaint)
            }
        }
        fillPaint.alpha = 255
    }

    private data class SkyColors(val top: Int, val mid: Int, val bot: Int, val nightStars: Float)

    private fun resolveSkyPalette(hour: Float): SkyColors {
        // Keyframes across 24 hours: warm soft morning, bright serene day, golden dusk, cozy dark night
        val nightTop = 0xFF0A0F24.toInt(); val nightMid = 0xFF131D3A.toInt(); val nightBot = 0xFF1C2545.toInt()
        val dawnTop = 0xFF3E3B6E.toInt();  val dawnMid = 0xFFC58A8B.toInt();  val dawnBot = 0xFFFAD0AE.toInt()
        val mornTop = 0xFF5CA8DC.toInt();  val mornMid = 0xFFAEDBF2.toInt();  val mornBot = 0xFFFFEDD2.toInt()
        val dayTop = 0xFF3B8EC7.toInt();   val dayMid = 0xFF8ECBE8.toInt();   val dayBot = 0xFFDFF4FB.toInt()
        val goldTop = 0xFF4A73B0.toInt();  val goldMid = 0xFFD99A88.toInt();  val goldBot = 0xFFFBE0B8.toInt()
        val duskTop = 0xFF282D5C.toInt();  val duskMid = 0xFF7B5487.toInt();  val duskBot = 0xFFC4827E.toInt()

        return when {
            hour < 4.5f -> SkyColors(nightTop, nightMid, nightBot, 1.0f)
            hour < 6.0f -> {
                val f = (hour - 4.5f) / 1.5f
                SkyColors(lerpColor(nightTop, dawnTop, f), lerpColor(nightMid, dawnMid, f), lerpColor(nightBot, dawnBot, f), 1f - f * 0.7f)
            }
            hour < 8.0f -> {
                val f = (hour - 6.0f) / 2.0f
                SkyColors(lerpColor(dawnTop, mornTop, f), lerpColor(dawnMid, mornMid, f), lerpColor(dawnBot, mornBot, f), (1f - f) * 0.2f)
            }
            hour < 11.0f -> {
                val f = (hour - 8.0f) / 3.0f
                SkyColors(lerpColor(mornTop, dayTop, f), lerpColor(mornMid, dayMid, f), lerpColor(mornBot, dayBot, f), 0f)
            }
            hour < 16.0f -> SkyColors(dayTop, dayMid, dayBot, 0f)
            hour < 18.0f -> {
                val f = (hour - 16.0f) / 2.0f
                SkyColors(lerpColor(dayTop, goldTop, f), lerpColor(dayMid, goldMid, f), lerpColor(dayBot, goldBot, f), 0f)
            }
            hour < 19.75f -> {
                val f = (hour - 18.0f) / 1.75f
                SkyColors(lerpColor(goldTop, duskTop, f), lerpColor(goldMid, duskMid, f), lerpColor(goldBot, duskBot, f), f * 0.45f)
            }
            hour < 21.5f -> {
                val f = (hour - 19.75f) / 1.75f
                SkyColors(lerpColor(duskTop, nightTop, f), lerpColor(duskMid, nightMid, f), lerpColor(duskBot, nightBot, f), 0.45f + f * 0.55f)
            }
            else -> SkyColors(nightTop, nightMid, nightBot, 1.0f)
        }
    }

    private fun ensureSphereShaders(r: Float) {
        val dimBucket = if (sleeping) 1 else if (isEveningWindDown) 2 else 0
        if (cachedSphereShader != null && abs(cachedSphereR - r) < 2f &&
            cachedSphereSkin == skin && cachedSphereDimBucket == dimBucket
        ) return

        cachedSphereR = r
        cachedSphereSkin = skin
        cachedSphereDimBucket = dimBucket

        val dimAmt = when (dimBucket) {
            1 -> 0.22f
            2 -> 0.08f
            else -> 0f
        }
        val topC = lerpColor(curPalette.coreTop, 0xFF1A2240.toInt(), dimAmt)
        val midC = lerpColor(curPalette.coreMid, 0xFF151C36.toInt(), dimAmt)
        val edgeC = lerpColor(curPalette.coreEdge, 0xFF0E1428.toInt(), dimAmt)

        cachedSphereShader = RadialGradient(
            -r * 0.28f, -r * 0.30f, r * 1.40f,
            intArrayOf(topC, midC, edgeC),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        val auraCol = curPalette.aura
        cachedAuraShader = RadialGradient(
            0f, 0f, r * 1.72f,
            intArrayOf(
                Color.argb(140, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol)),
                Color.argb(46, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol)),
                Color.argb(0, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol))
            ),
            floatArrayOf(0.28f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )

        val rimCol = curPalette.rim
        cachedRimShader = RadialGradient(
            r * 0.42f, r * 0.48f, r * 1.25f,
            intArrayOf(
                Color.argb(0, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Color.argb(72, Color.red(rimCol), Color.green(rimCol), Color.blue(rimCol))
            ),
            floatArrayOf(0f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )

        cachedShadowShader = RadialGradient(
            0f, 0f, r * 0.92f,
            intArrayOf(0x66060918, 0x22060918, 0x00060918),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )

        cachedInnerHighlightShader = RadialGradient(
            0f, 0f, r * 0.36f,
            intArrayOf(0xB8FFFFFF.toInt(), 0x38FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )

        cachedCupShader = LinearGradient(
            -r * 0.2f, 0f, r * 0.2f, 0f,
            intArrayOf(0xFFFFF8EE.toInt(), 0xFFE9DFD2.toInt(), 0xFFD0C2B1.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        cachedSnackShader = RadialGradient(
            -r * 0.05f, -r * 0.05f, r * 0.22f,
            intArrayOf(0xFFFFE1B5.toInt(), 0xFFE8A45D.toInt(), 0xFFBC7433.toInt()),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun drawFace(canvas: Canvas, r: Float, t: Float) {
        val eyeOffsetX = r * 0.31f
        val eyeOffsetY = -r * 0.10f
        val eyeW = r * 0.145f
        val eyeH = r * 0.17f
        val pupilShiftX = lookX * r * 0.048f
        val pupilShiftY = lookY * r * 0.042f

        val ink = curPalette.ink
        val blushAlpha = (78f + blushBoost * 95f).toInt().coerceIn(55, 190)

        // Rosy soft cheeks
        val cheekCol = curPalette.blush
        fillPaint.color = Color.argb(blushAlpha, Color.red(cheekCol), Color.green(cheekCol), Color.blue(cheekCol))
        rect.set(-r * 0.54f, r * 0.08f, -r * 0.30f, r * 0.23f)
        canvas.drawOval(rect, fillPaint)
        rect.set(r * 0.30f, r * 0.08f, r * 0.54f, r * 0.23f)
        canvas.drawOval(rect, fillPaint)

        // Eyebrows (expressive minimal curved strokes)
        strokePaint.color = Color.argb(190, Color.red(ink), Color.green(ink), Color.blue(ink))
        strokePaint.strokeWidth = max(3f, r * 0.036f)
        val browLift = when (mood) {
            Mood.SURPRISED -> -r * 0.07f
            Mood.CURIOUS -> -r * 0.035f
            Mood.YAWN -> -r * 0.02f
            else -> 0f
        }
        val leftBrowAngle = when {
            sleeping -> 0.05f
            mood == Mood.CURIOUS -> -0.18f
            mood == Mood.LOVE || mood == Mood.HAPPY -> -0.06f
            else -> 0f
        }
        val rightBrowAngle = when {
            sleeping -> -0.05f
            mood == Mood.CURIOUS -> 0.22f
            mood == Mood.LOVE || mood == Mood.HAPPY -> 0.06f
            else -> 0f
        }

        drawSoftBrow(canvas, -eyeOffsetX, eyeOffsetY - r * 0.26f + browLift, r * 0.14f, leftBrowAngle)
        drawSoftBrow(canvas, eyeOffsetX, eyeOffsetY - r * 0.26f + browLift, r * 0.14f, rightBrowAngle)

        // Eyes
        drawEye(canvas, -eyeOffsetX, eyeOffsetY, eyeW, eyeH, pupilShiftX, pupilShiftY, isLeft = true, r = r)
        drawEye(canvas, eyeOffsetX, eyeOffsetY, eyeW, eyeH, pupilShiftX, pupilShiftY, isLeft = false, r = r)

        // Mouth
        drawMouth(canvas, r, t, ink)
    }

    private fun drawSoftBrow(canvas: Canvas, cx: Float, cy: Float, halfLen: Float, arch: Float) {
        path.reset()
        path.moveTo(cx - halfLen, cy + halfLen * arch * 0.5f)
        path.quadTo(cx, cy - halfLen * 0.35f - abs(arch) * halfLen * 0.6f, cx + halfLen, cy - halfLen * arch * 0.5f)
        canvas.drawPath(path, strokePaint)
    }

    private fun drawEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        px: Float,
        py: Float,
        isLeft: Boolean,
        r: Float
    ) {
        val ink = curPalette.ink
        val strokeW = max(3.5f, r * 0.048f)

        // Sleeping or happy-closed arc eyes (also used for Chai sipping & winking!)
        if (sleeping || mood == Mood.CHAI_SIP || (mood == Mood.WINK && !isLeft) || mood == Mood.YAWN || blinkProgress > 0.72f) {
            strokePaint.color = ink
            strokePaint.strokeWidth = strokeW
            path.reset()
            val arcDir = if (sleeping) 0.52f else if (mood == Mood.CHAI_SIP || mood == Mood.WINK) -0.58f else 0.15f
            path.moveTo(cx - w * 0.9f, cy + (if (arcDir > 0f) -h * 0.1f else h * 0.2f))
            path.quadTo(cx, cy + h * arcDir, cx + w * 0.9f, cy + (if (arcDir > 0f) -h * 0.1f else h * 0.2f))
            canvas.drawPath(path, strokePaint)
            return
        }

        // Cute glowing heart-shaped eyes on Love mood!
        if (mood == Mood.LOVE) {
            fillPaint.color = 0xFFE53E6B.toInt()
            val sz = w * 1.15f
            canvas.save()
            canvas.translate(cx, cy + sz * 0.05f)
            path.reset()
            path.moveTo(0f, sz * 0.52f)
            path.cubicTo(-sz * 1.1f, -sz * 0.15f, -sz * 0.55f, -sz * 1.05f, 0f, -sz * 0.35f)
            path.cubicTo(sz * 0.55f, -sz * 1.05f, sz * 1.1f, -sz * 0.15f, 0f, sz * 0.52f)
            path.close()
            canvas.drawPath(path, fillPaint)
            // Tiny glossy highlight
            fillPaint.color = 0xCCFFFFFF.toInt()
            canvas.drawCircle(-sz * 0.3f, -sz * 0.25f, sz * 0.15f, fillPaint)
            canvas.restore()
            return
        }

        // Open glossy expressive emoji-reel eye
        val openScaleY = (1f - blinkProgress * 0.85f).coerceIn(0.15f, 1f) * when (mood) {
            Mood.SURPRISED -> 1.18f
            Mood.CURIOUS -> if (isLeft) 1.06f else 0.94f
            else -> 1f
        }
        val curW = if (mood == Mood.SURPRISED) w * 1.12f else w
        val curH = h * openScaleY

        // Soft white sclera subtle halo for crisp 3D depth
        fillPaint.color = 0xF5FFFDF8.toInt()
        rect.set(cx - curW * 1.12f, cy - curH * 1.08f, cx + curW * 1.12f, cy + curH * 1.08f)
        canvas.drawOval(rect, fillPaint)

        // Rich dark pupil tracking touch point smoothly
        val irisR = min(curW, curH) * 0.78f
        val irisX = cx + px
        val irisY = cy + py
        fillPaint.color = ink
        canvas.drawCircle(irisX, irisY, irisR, fillPaint)

        // Primary specular sparkle catchlight
        fillPaint.color = Color.WHITE
        canvas.drawCircle(irisX - irisR * 0.34f, irisY - irisR * 0.36f, irisR * 0.34f, fillPaint)
        // Secondary subtle tiny catchlight
        fillPaint.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(irisX + irisR * 0.30f, irisY + irisR * 0.28f, irisR * 0.15f, fillPaint)
    }

    private fun drawMouth(canvas: Canvas, r: Float, t: Float, ink: Int) {
        val my = r * 0.24f
        val strokeW = max(3.5f, r * 0.044f)
        strokePaint.color = ink
        strokePaint.strokeWidth = strokeW

        when {
            sleeping -> {
                // Soft calm sleeping breath mouth
                val breathR = r * (0.048f + sin(t * 1.35f) * 0.012f)
                fillPaint.color = Color.argb(170, Color.red(ink), Color.green(ink), Color.blue(ink))
                canvas.drawCircle(0f, my + r * 0.02f, breathR, fillPaint)
            }
            mood == Mood.YAWN -> {
                // Gentle cute yawn oval
                val openH = r * (0.14f + sin(t * 3.5f) * 0.025f)
                fillPaint.color = 0xFF6B2D26.toInt()
                rect.set(-r * 0.11f, my - openH * 0.55f, r * 0.11f, my + openH * 0.75f)
                canvas.drawOval(rect, fillPaint)
                strokePaint.color = ink
                canvas.drawOval(rect, strokePaint)
            }
            mood == Mood.SURPRISED -> {
                fillPaint.color = 0xFF6B2D26.toInt()
                canvas.drawCircle(0f, my + r * 0.02f, r * 0.095f, fillPaint)
                strokePaint.color = ink
                canvas.drawCircle(0f, my + r * 0.02f, r * 0.095f, strokePaint)
            }
            mood == Mood.FOOD_MUNCH -> {
                // Rhythmic cute chewing mouth
                val chew = abs(sin(t * 10.5f))
                val mw = r * (0.14f + chew * 0.05f)
                val mh = r * (0.03f + chew * 0.07f)
                fillPaint.color = 0xFF7A3229.toInt()
                rect.set(-mw, my - mh * 0.4f, mw, my + mh * 0.9f)
                canvas.drawOval(rect, fillPaint)
                strokePaint.color = ink
                path.reset()
                path.moveTo(-mw * 1.1f, my)
                path.quadTo(0f, my + mh * 1.1f, mw * 1.1f, my)
                canvas.drawPath(path, strokePaint)
            }
            mood == Mood.CHAI_SIP -> {
                // Satisfied warm sip smile
                path.reset()
                path.moveTo(-r * 0.10f, my - r * 0.01f)
                path.quadTo(0f, my + r * 0.09f, r * 0.10f, my - r * 0.01f)
                canvas.drawPath(path, strokePaint)
            }
            mood == Mood.HAPPY || mood == Mood.LOVE -> {
                // Joyful open smile with soft rosy tongue
                path.reset()
                path.moveTo(-r * 0.22f, my - r * 0.03f)
                path.quadTo(0f, my + r * 0.22f, r * 0.22f, my - r * 0.03f)
                path.close()
                fillPaint.color = 0xFF6B2D26.toInt()
                canvas.drawPath(path, fillPaint)
                fillPaint.color = 0xFFFF8896.toInt()
                rect.set(-r * 0.10f, my + r * 0.04f, r * 0.10f, my + r * 0.13f)
                canvas.drawOval(rect, fillPaint)
                strokePaint.color = ink
                canvas.drawPath(path, strokePaint)
            }
            mood == Mood.WINK -> {
                path.reset()
                path.moveTo(-r * 0.15f, my + r * 0.01f)
                path.quadTo(r * 0.02f, my + r * 0.14f, r * 0.18f, my - r * 0.04f)
                canvas.drawPath(path, strokePaint)
            }
            mood == Mood.CURIOUS -> {
                path.reset()
                path.moveTo(-r * 0.11f, my + r * 0.02f)
                path.quadTo(r * 0.02f, my - r * 0.02f, r * 0.13f, my + r * 0.04f)
                canvas.drawPath(path, strokePaint)
            }
            else -> {
                // Clean soft resting smile
                path.reset()
                path.moveTo(-r * 0.15f, my)
                path.quadTo(0f, my + r * 0.12f, r * 0.15f, my)
                canvas.drawPath(path, strokePaint)
            }
        }
    }

    /** Minimal procedural ceramic chai/coffee cup with softly animated curved steam (zero text/PNG). */
    private fun drawChaiCupProp(canvas: Canvas, r: Float, t: Float) {
        val sipNod = sin(t * 2.2f) * r * 0.035f
        val cx = r * 0.62f
        val cy = r * 0.34f + sipNod
        val cw = r * 0.24f
        val ch = r * 0.21f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-12f + sin(t * 2.2f) * 8f)

        // Tiny cup handle
        strokePaint.color = 0xFFE9DFD2.toInt()
        strokePaint.strokeWidth = max(3f, r * 0.035f)
        rect.set(cw * 0.55f, -ch * 0.45f, cw * 1.18f, ch * 0.35f)
        canvas.drawArc(rect, -85f, 185f, false, strokePaint)

        // Ceramic cup body
        fillPaint.shader = cachedCupShader
        rect.set(-cw * 0.72f, -ch * 0.62f, cw * 0.72f, ch * 0.72f)
        canvas.drawRoundRect(rect, cw * 0.35f, cw * 0.35f, fillPaint)
        fillPaint.shader = null

        // Warm chai/coffee surface inside rim
        fillPaint.color = 0xFF8C5530.toInt()
        rect.set(-cw * 0.60f, -ch * 0.68f, cw * 0.60f, -ch * 0.36f)
        canvas.drawOval(rect, fillPaint)

        // Gentle animated rising steam ribbons (pure bezier lines)
        strokePaint.color = 0x99FFFFFF.toInt()
        strokePaint.strokeWidth = max(2.2f, r * 0.022f)
        for (i in 0 until 2) {
            val sx = (i - 0.5f) * cw * 0.45f
            val wave = sin(t * 3.4f + i * 2.1f) * cw * 0.16f
            steamPath.reset()
            steamPath.moveTo(sx, -ch * 0.85f)
            steamPath.cubicTo(
                sx + wave, -ch * 1.35f,
                sx - wave, -ch * 1.75f,
                sx + wave * 0.6f, -ch * 2.15f
            )
            canvas.drawPath(steamPath, strokePaint)
        }

        canvas.restore()
    }

    /** Minimal procedural rounded biscuit/mochi snack prop for cute food/munching mood. */
    private fun drawMunchProp(canvas: Canvas, r: Float, t: Float) {
        val bob = abs(sin(t * 5.2f)) * r * 0.04f
        val cx = -r * 0.56f
        val cy = r * 0.34f - bob
        val sr = r * 0.145f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(14f + sin(t * 5.2f) * 7f)

        fillPaint.shader = cachedSnackShader
        canvas.drawCircle(0f, 0f, sr, fillPaint)
        fillPaint.shader = null

        // Tiny glossy choco chips / dots
        fillPaint.color = 0xFF6B3E22.toInt()
        canvas.drawCircle(-sr * 0.34f, -sr * 0.22f, sr * 0.13f, fillPaint)
        canvas.drawCircle(sr * 0.28f, -sr * 0.30f, sr * 0.11f, fillPaint)
        canvas.drawCircle(sr * 0.15f, sr * 0.30f, sr * 0.13f, fillPaint)
        canvas.drawCircle(-sr * 0.28f, sr * 0.32f, sr * 0.10f, fillPaint)

        // Crisp subtle top-left sheen highlight
        fillPaint.color = 0x55FFFFFF
        canvas.drawCircle(-sr * 0.28f, -sr * 0.34f, sr * 0.26f, fillPaint)
        canvas.restore()
    }

    private fun drawRipples(canvas: Canvas, dt: Float) {
        for (rip in ripples) {
            if (!rip.active) continue
            rip.life -= dt * 2.1f
            if (rip.life <= 0f) {
                rip.active = false
                continue
            }
            val p = 1f - rip.life
            val eased = 1f - (1f - p) * (1f - p)
            val rad = rip.startR + eased * (rip.endR - rip.startR)
            val a = (rip.life * Color.alpha(rip.color)).toInt().coerceIn(0, 255)
            strokePaint.color = Color.argb(a, Color.red(rip.color), Color.green(rip.color), Color.blue(rip.color))
            strokePaint.strokeWidth = max(1.8f, 3.8f * rip.life)
            canvas.drawCircle(rip.x, rip.y, rad, strokePaint)
        }
        strokePaint.alpha = 255
    }

    private fun drawSparkles(canvas: Canvas, dt: Float) {
        for (s in sparkles) {
            if (!s.active) continue
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.vy += sphereR * 0.65f * dt
            s.rot += s.rotSpeed * dt
            s.life -= s.decay * dt
            if (s.life <= 0f) {
                s.active = false
                continue
            }
            val a = (s.life.coerceIn(0f, 1f) * 255f).toInt()
            fillPaint.color = Color.argb(a, Color.red(s.color), Color.green(s.color), Color.blue(s.color))
            val sz = s.size * (0.55f + s.life * 0.55f)
            val inner = sz * 0.28f
            canvas.save()
            canvas.translate(s.x, s.y)
            canvas.rotate(s.rot)
            path.reset()
            path.moveTo(0f, -sz); path.lineTo(inner, -inner)
            path.lineTo(sz, 0f); path.lineTo(inner, inner)
            path.lineTo(0f, sz); path.lineTo(-inner, inner)
            path.lineTo(-sz, 0f); path.lineTo(-inner, -inner)
            path.close()
            canvas.drawPath(path, fillPaint)
            canvas.restore()
        }
        fillPaint.alpha = 255
    }
}
