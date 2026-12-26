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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class OrbiRenderer(private val audioEngine: OrbiAudioEngine) {

    private data class PetPalette(
        val key: String,
        val main: Int,
        val light: Int,
        val dark: Int,
        val belly: Int,
        val cheek: Int
    )

    private data class Star(
        val x: Float,
        val y: Float,
        val r: Float,
        val phase: Float,
        val speed: Float,
        val isCross: Boolean
    )

    private data class Bubble(
        var x: Float,
        var y: Float,
        val r: Float,
        val speed: Float,
        val swayAmp: Float,
        val swayFreq: Float,
        val phase: Float,
        val alpha: Float
    )

    private data class SkyMote(
        var x: Float,
        var y: Float,
        val size: Float,
        val speedX: Float,
        val speedY: Float,
        val phase: Float,
        val angle: Float
    )

    private data class DistantBird(
        var x: Float,
        val y: Float,
        val scale: Float,
        val speed: Float,
        val flapPhase: Float
    )

    private data class Cloud(
        val x: Float,
        val y: Float,
        val scale: Float,
        val speed: Float
    )

    private data class SkylineBlock(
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
        private const val REF_R = 100f
    }

    private val petNatural = mapOf(
        "orbi" to PetPalette("orbi", 0xFFFFCE3A.toInt(), 0xFFFFF4B8.toInt(), 0xFFE08E00.toInt(), 0xFFFFF8D6.toInt(), 0xFFFF7B89.toInt()),
        "dog" to PetPalette("dog", 0xFFD49359.toInt(), 0xFFF3CBA1.toInt(), 0xFF8C5324.toInt(), 0xFFFBF0DE.toInt(), 0xFFFF8890.toInt()),
        "cat" to PetPalette("cat", 0xFFF5A460.toInt(), 0xFFFFD7B0.toInt(), 0xFFB86022.toInt(), 0xFFFFF4E6.toInt(), 0xFFFF829A.toInt()),
        "bird" to PetPalette("bird", 0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF0284C7.toInt(), 0xFFF0F9FF.toInt(), 0xFFFF85A1.toInt()),
        "bunny" to PetPalette("bunny", 0xFFF5EFEA.toInt(), 0xFFFFFFFF.toInt(), 0xFFCDBFB6.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF90A6.toInt()),
        "panda" to PetPalette("panda", 0xFFF7F9FC.toInt(), 0xFFFFFFFF.toInt(), 0xFFCBD2DF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF90A6.toInt()),
        "fox" to PetPalette("fox", 0xFFF26B21.toInt(), 0xFFFFA870.toInt(), 0xFFAD3B05.toInt(), 0xFFFFF6EE.toInt(), 0xFFFF7A90.toInt()),
        "bear" to PetPalette("bear", 0xFF9C623B.toInt(), 0xFFCD9268.toInt(), 0xFF613417.toInt(), 0xFFEBC3A2.toInt(), 0xFFFF808E.toInt()),
        "frog" to PetPalette("frog", 0xFF55CE5B.toInt(), 0xFFA2F2A4.toInt(), 0xFF24852D.toInt(), 0xFFDCFCE0.toInt(), 0xFFFF8AA4.toInt()),
        "penguin" to PetPalette("penguin", 0xFF27334A.toInt(), 0xFF4C5F82.toInt(), 0xFF141B29.toInt(), 0xFFF8FAFC.toInt(), 0xFFFF889C.toInt()),
        "alien" to PetPalette("alien", 0xFF4ADE80.toInt(), 0xFFBBF7D0.toInt(), 0xFF15803D.toInt(), 0xFFDCFCE7.toInt(), 0xFF67E8F9.toInt())
    )

    private val skinPalettes = mapOf(
        "gold" to PetPalette("gold", 0xFFFFD23F.toInt(), 0xFFFFF3A8.toInt(), 0xFFD99100.toInt(), 0xFFFFF7CC.toInt(), 0xFFFF7B89.toInt()),
        "peach" to PetPalette("peach", 0xFFFF9E7D.toInt(), 0xFFFFD2C2.toInt(), 0xFFD96443.toInt(), 0xFFFFEAE3.toInt(), 0xFFFF5C77.toInt()),
        "mint" to PetPalette("mint", 0xFF5CE1A6.toInt(), 0xFFB0F7D6.toInt(), 0xFF239E68.toInt(), 0xFFDCFCEB.toInt(), 0xFFFF7B9C.toInt()),
        "cyan" to PetPalette("cyan", 0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF0284C7.toInt(), 0xFFE0F2FE.toInt(), 0xFFFF7B9C.toInt()),
        "lavender" to PetPalette("lavender", 0xFFB794F4.toInt(), 0xFFE9D8FD.toInt(), 0xFF7C4DFF.toInt(), 0xFFF3E8FF.toInt(), 0xFFFF7EB6.toInt()),
        "rose" to PetPalette("rose", 0xFFFB7185.toInt(), 0xFFFECDD3.toInt(), 0xFFBE123C.toInt(), 0xFFFFE4E6.toInt(), 0xFFFF4769.toInt()),
        "midnight" to PetPalette("midnight", 0xFFF59E0B.toInt(), 0xFFFDE68A.toInt(), 0xFFB45309.toInt(), 0xFFFEF3C7.toInt(), 0xFFFF758F.toInt())
    )

    // Config state (no SFX!)
    @Volatile private var petType = "orbi"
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

    // Physics & animation state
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

    private var lastFrameNanos = 0L
    private var isVisible = true
    private var isPointerDown = false
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var lastTapMs = 0L
    private var rubHeartCooldown = 0f

    private val rng = Random(SystemClock.elapsedRealtime())

    // Sky elements (fixed pools, zero GC allocations)
    private val stars = Array(64) { i ->
        Star(
            x = rng.nextFloat(),
            y = rng.nextFloat() * 0.68f,
            r = if (i % 7 == 0) 2.6f + rng.nextFloat() * 1.4f else 1.1f + rng.nextFloat() * 1.7f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            speed = 1.1f + rng.nextFloat() * 2.4f,
            isCross = (i % 7 == 0)
        )
    }

    private val bubbles = Array(18) {
        Bubble(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            r = 8f + rng.nextFloat() * 22f,
            speed = 0.022f + rng.nextFloat() * 0.032f,
            swayAmp = 0.012f + rng.nextFloat() * 0.018f,
            swayFreq = 0.6f + rng.nextFloat() * 0.9f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            alpha = 0.14f + rng.nextFloat() * 0.18f
        )
    }

    private val skyMotes = Array(26) {
        SkyMote(
            x = rng.nextFloat(),
            y = rng.nextFloat() * 0.85f,
            size = 3.5f + rng.nextFloat() * 6.5f,
            speedX = (rng.nextFloat() - 0.35f) * 0.04f,
            speedY = 0.015f + rng.nextFloat() * 0.025f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            angle = rng.nextFloat() * 360f
        )
    }

    private val distantBirds = Array(4) { i ->
        DistantBird(
            x = (i * 0.28f + rng.nextFloat() * 0.12f) % 1.2f,
            y = 0.14f + (i % 3) * 0.07f,
            scale = 0.7f + rng.nextFloat() * 0.45f,
            speed = 0.038f + rng.nextFloat() * 0.022f,
            flapPhase = rng.nextFloat() * (2f * PI.toFloat())
        )
    }

    private val clouds = Array(5) { i ->
        Cloud(
            x = (i / 5f) + rng.nextFloat() * 0.14f,
            y = 0.11f + (i % 3) * 0.085f,
            scale = 0.78f + rng.nextFloat() * 0.50f,
            speed = 0.006f + rng.nextFloat() * 0.006f
        )
    }

    private val skylineBlocks = listOf(
        SkylineBlock(0.08f, intArrayOf(1, 0, 1)),
        SkylineBlock(0.14f, intArrayOf(1, 1, 0, 1)),
        SkylineBlock(0.11f, intArrayOf(0, 1, 1)),
        SkylineBlock(0.17f, intArrayOf(1, 1, 1, 0, 1)),
        SkylineBlock(0.09f, intArrayOf(0, 1, 0)),
        SkylineBlock(0.15f, intArrayOf(1, 0, 1, 1)),
        SkylineBlock(0.12f, intArrayOf(1, 1, 0)),
        SkylineBlock(0.16f, intArrayOf(0, 1, 1, 1, 0)),
        SkylineBlock(0.10f, intArrayOf(1, 0, 1)),
        SkylineBlock(0.13f, intArrayOf(1, 1, 0, 1))
    )

    private val particlePool = Array(64) { VectorParticle() }
    private val ripplePool = Array(6) { TouchRipple() }

    // Pre-allocated Paints & Paths
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val tempPath = Path()
    private val tempRect = RectF()

    // Cached Shaders (ZERO per-frame shader allocations!)
    private var cachedSkyKey = ""
    private var cachedSkyH = -1f
    private var cachedSkyShader: LinearGradient? = null

    private var cachedPalKey = ""
    private var cachedBodyShader: RadialGradient? = null
    private var cachedAuraShader: RadialGradient? = null
    private var cachedAlienBulbShader: RadialGradient? = null
    private var cachedAlienHaloShader: RadialGradient? = null

    private var cachedAuroraH = -1f
    private var cachedAuroraGrad1: LinearGradient? = null
    private var cachedAuroraGrad2: LinearGradient? = null
    private var cachedAuroraGrad3: LinearGradient? = null

    private var cachedHorizonH = -1f
    private var cachedHorizonKey = ""
    private var cachedHorizonShader: LinearGradient? = null

    private val shadowShader = RadialGradient(
        0f, 0f, REF_R,
        0x48000000, 0x00000000,
        Shader.TileMode.CLAMP
    )
    private val moonHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x66DCEBFF, 0x26A8C5F0, 0x00A8C5F0),
        floatArrayOf(0.28f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val moonBodyShader = LinearGradient(
        -45f, -45f, 45f, 45f,
        intArrayOf(0xFFFFFEF5.toInt(), 0xFFECF1F8.toInt(), 0xFFBCC7D8.toInt()),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val moonClassicHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x80FFF9D6.toInt(), 0x33FFE8A3, 0x00FFE8A3),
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
        intArrayOf(0x88FFEC99.toInt(), 0x33FFD166, 0x00FFD166),
        floatArrayOf(0.25f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val bubbleFillShader = RadialGradient(
        -28f, -32f, 120f,
        intArrayOf(0x55FFFFFF, 0x16E0F2FE, 0x28BAE6FD),
        floatArrayOf(0f, 0.68f, 1f),
        Shader.TileMode.CLAMP
    )

    fun applyConfigJson(rawJson: String) {
        try {
            val obj = JSONObject(rawJson)
            val incomingPet = obj.optString("petType", "orbi")
            petType = if (incomingPet == "owl") "bird" else incomingPet
            gender = obj.optString("gender", "neutral")
            vibe = obj.optString("vibe", "cute")
            skin = obj.optString("skin", "natural")
            accessory = obj.optString("accessory", "auto")
            skyMode = obj.optString("skyMode", "auto")
            sizeScale = obj.optDouble("sizeScale", 1.0).toFloat().coerceIn(0.65f, 1.45f)
            posY = obj.optDouble("posY", 0.54).toFloat().coerceIn(0.28f, 0.78f)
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

            audioEngine.syncAmbient(musicMode, musicVolume, isVisible)
        } catch (_: Exception) {
        }
    }

    fun setVisible(visible: Boolean) {
        isVisible = visible
        isPointerDown = false
        if (visible) {
            lastFrameNanos = System.nanoTime()
            audioEngine.syncAmbient(musicMode, musicVolume, true)
        } else {
            audioEngine.stopAmbient()
        }
    }

    fun onSurfaceSizeChanged(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        widthPx = w
        heightPx = h
        orbiX = w * 0.5f
        orbiY = h * posY
        cachedSkyH = -1f
        cachedAuroraH = -1f
        cachedHorizonH = -1f
    }

    fun triggerDemoTrick() {
        previewSleepTimer = 0f
        spinTimer = spinTotal
        orbiVy = -370f
        squashX = 0.80f
        squashY = 1.24f
        val moods = arrayOf("happy", "love", "wink", "silly")
        setMood(moods[rng.nextInt(moods.size)], 2.6f)
        val pal = getPalette()
        emitTapFx(orbiX, orbiY, pal.light, isDouble = true, isLove = false)
    }

    fun triggerQuickMood(action: String) {
        val pal = getPalette()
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
                    previewSleepTimer = 12f
                    setMood("idle", 0.1f)
                    spawnBurst(orbiX + orbiR * 0.4f, orbiY - orbiR * 0.6f, KIND_ZZZ, 0xFFE0E7FF.toInt(), 2)
                }
            }
            "love" -> {
                previewSleepTimer = 0f
                setMood("love", 2.8f)
                orbiVy = -240f
                squashX = 1.16f
                squashY = 0.86f
                emitTapFx(orbiX, orbiY, 0xFFFF5C8A.toInt(), isDouble = false, isLove = true)
            }
            else -> {
                previewSleepTimer = 0f
                setMood("happy", 2.6f)
                orbiVy = -265f
                squashX = 1.18f
                squashY = 0.82f
                emitTapFx(orbiX, orbiY, pal.light, isDouble = false, isLove = false)
            }
        }
    }

    private fun emitTapFx(x: Float, y: Float, color: Int, isDouble: Boolean, isLove: Boolean) {
        val pal = getPalette()
        when (fxStyle) {
            "classic" -> {
                val em = when {
                    isDouble -> "✨"
                    isLove -> "❤️"
                    else -> "⭐"
                }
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
                val em = when {
                    isDouble -> "✨"
                    isLove -> "❤️"
                    else -> "⭐"
                }
                spawnEmojiBurst(x, y, em, if (isDouble) 4 else 2)
            }
        }
    }

    fun onPointerDown(x: Float, y: Float) {
        isPointerDown = true
        lastPointerX = x
        lastPointerY = y
        lookAtPoint(x, y, 2.1f)
        targetTiltDeg = ((x - orbiX) / max(150f, widthPx * 0.5f)).coerceIn(-1f, 1f) * 9f

        val pal = getPalette()
        if (previewSleepTimer > 0f || (isSleepSchedule() && wakeOverrideTimer <= 0f)) {
            previewSleepTimer = 0f
            wakeOverrideTimer = 18f
            setMood("surprised", 1.9f)
            orbiVy = -240f
            squashX = 1.20f
            squashY = 0.80f
            spawnRipple(x, y, 0xFFA5B4FC.toInt(), false)
            if (fxStyle == "classic" || fxStyle == "mix") {
                spawnEmojiBurst(orbiX, orbiY - orbiR * 0.55f, "💤", 3)
            } else {
                spawnBurst(orbiX, orbiY - orbiR * 0.65f, KIND_ZZZ, 0xFFE0E7FF.toInt(), 2)
            }
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs < 330L) {
            spinTimer = spinTotal
            orbiVy = -410f
            squashX = 0.80f
            squashY = 1.24f
            setMood("happy", 2.7f)
            emitTapFx(x, y, 0xFFFFD43B.toInt(), isDouble = true, isLove = false)
        } else {
            val moods = arrayOf("happy", "love", "surprised", "wink", "silly")
            val pick = moods[rng.nextInt(moods.size)]
            setMood(pick, 2.3f)
            orbiVy = -260f * getEnergyMultiplier()
            squashX = 1.22f
            squashY = 0.78f
            val rColor = if (pick == "love") 0xFFFF5C8A.toInt() else pal.light
            emitTapFx(x, y, rColor, isDouble = false, isLove = (pick == "love"))
        }
        lastTapMs = now
    }

    fun onPointerMove(x: Float, y: Float) {
        lookAtPoint(x, y, 1.5f)
        if (!isPointerDown) return
        val dist = hypot(x - lastPointerX, y - lastPointerY)
        if (dist > 8f) {
            pettingEnergy += dist * 0.018f
            targetTiltDeg = ((x - orbiX) / max(150f, widthPx * 0.5f)).coerceIn(-1f, 1f) * 8f
            if (touchTrail && trailCooldown <= 0f) {
                spawnTrailOrb(x, y, getPalette().light)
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

    private fun getPalette(): PetPalette {
        if (skin != "natural") {
            skinPalettes[skin]?.let { return it }
        }
        return petNatural[petType] ?: petNatural.getValue("orbi")
    }

    private fun ensurePaletteShaders(pal: PetPalette) {
        if (cachedPalKey == pal.key && cachedBodyShader != null) return
        cachedPalKey = pal.key
        cachedBodyShader = RadialGradient(
            -30f, -34f, 136f,
            intArrayOf(pal.light, pal.main, pal.dark),
            floatArrayOf(0.08f, 0.56f, 1.0f),
            Shader.TileMode.CLAMP
        )
        val mainR = Color.red(pal.main)
        val mainG = Color.green(pal.main)
        val mainB = Color.blue(pal.main)
        val haloMid = Color.argb(120, mainR, mainG, mainB)
        val haloZero = Color.argb(0, mainR, mainG, mainB)
        cachedAlienHaloShader = RadialGradient(
            0f, 0f, 36f,
            intArrayOf(pal.light, haloMid, haloZero),
            floatArrayOf(0.18f, 0.55f, 1.0f),
            Shader.TileMode.CLAMP
        )
        cachedAlienBulbShader = RadialGradient(
            -4f, -4f, 15f,
            intArrayOf(Color.WHITE, pal.light, pal.main),
            floatArrayOf(0.0f, 0.45f, 1.0f),
            Shader.TileMode.CLAMP
        )
        cachedAuraShader = RadialGradient(
            0f, 0f, 175f,
            intArrayOf(
                Color.argb(102, mainR, mainG, mainB),
                Color.argb(38, Color.red(pal.light), Color.green(pal.light), Color.blue(pal.light)),
                Color.argb(0, mainR, mainG, mainB)
            ),
            floatArrayOf(0.18f, 0.62f, 1.0f),
            Shader.TileMode.CLAMP
        )
    }

    private fun damp(a: Float, b: Float, lambda: Float, dt: Float): Float {
        return a + (b - a) * (1f - exp(-lambda * dt))
    }

    private fun isSleepSchedule(): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (sleepHour == wakeHour) return false
        return if (sleepHour > wakeHour) {
            h >= sleepHour || h < wakeHour
        } else {
            h in sleepHour until wakeHour
        }
    }

    private fun isCurrentlySleeping(): Boolean = previewSleepTimer > 0f || (isSleepSchedule() && wakeOverrideTimer <= 0f)

    private fun resolveSkyKey(): String {
        if (skyMode != "auto") return skyMode
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            h in 5..7 -> "sunrise"
            h in 8..16 -> "day"
            h in 17..19 -> "sunset"
            else -> "night"
        }
    }

    private fun resolveAccessory(sleeping: Boolean): String {
        if (accessory != "auto") return accessory
        if (sleeping) return "nightcap"
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            h in 7..9 -> "chai"
            h in 11..15 -> "sunglasses"
            h in 18..21 -> "headphones"
            else -> "none"
        }
    }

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

    private fun spawnRipple(x: Float, y: Float, color: Int, isDouble: Boolean) {
        for (rip in ripplePool) {
            if (!rip.active) {
                rip.active = true
                rip.x = x
                rip.y = y
                rip.life = 1f
                rip.maxRadius = if (isDouble) min(widthPx, heightPx) * 0.34f else min(widthPx, heightPx) * 0.22f
                rip.color = color
                rip.isDouble = isDouble
                return
            }
        }
        // Recycle oldest slot
        val rip = ripplePool[0]
        rip.active = true
        rip.x = x
        rip.y = y
        rip.life = 1f
        rip.maxRadius = if (isDouble) min(widthPx, heightPx) * 0.34f else min(widthPx, heightPx) * 0.22f
        rip.color = color
        rip.isDouble = isDouble
    }

    private fun spawnBurst(x: Float, y: Float, kind: Int, color: Int, count: Int) {
        var spawned = 0
        for (p in particlePool) {
            if (!p.active) {
                val ang = if (kind == KIND_ZZZ) {
                    (-PI.toFloat() * 0.35f) + (rng.nextFloat() - 0.5f) * 0.35f
                } else {
                    (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 2.8f
                }
                val spd = when (kind) {
                    KIND_ZZZ -> 48f + rng.nextFloat() * 22f
                    KIND_DOT -> 110f + rng.nextFloat() * 190f
                    else -> 95f + rng.nextFloat() * 175f
                }
                p.active = true
                p.x = x + (rng.nextFloat() - 0.5f) * 28f
                p.y = y + (rng.nextFloat() - 0.5f) * 22f
                p.vx = cos(ang) * spd
                p.vy = sin(ang) * spd - (if (kind == KIND_ZZZ) 25f else 45f)
                p.life = 1.0f
                p.decay = when (kind) {
                    KIND_ZZZ -> 0.55f + rng.nextFloat() * 0.20f
                    KIND_DOT -> 1.15f + rng.nextFloat() * 0.55f
                    else -> 0.85f + rng.nextFloat() * 0.45f
                }
                p.size = when (kind) {
                    KIND_HEART -> 13f + rng.nextFloat() * 9f
                    KIND_SPARKLE -> 10f + rng.nextFloat() * 10f
                    KIND_ZZZ -> 22f + rng.nextFloat() * 10f
                    else -> 4.5f + rng.nextFloat() * 4.5f
                }
                p.rot = rng.nextFloat() * 360f
                p.rotSpeed = (rng.nextFloat() - 0.5f) * 180f
                p.color = color
                p.kind = kind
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
                p.vx = cos(ang) * spd
                p.vy = sin(ang) * spd - 40f
                p.life = 1.0f
                p.decay = 0.80f + rng.nextFloat() * 0.42f
                p.size = 28f + rng.nextFloat() * 18f
                p.rot = 0f
                p.rotSpeed = 0f
                p.color = Color.WHITE
                p.kind = KIND_EMOJI
                p.emoji = symbol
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
                p.vx = (rng.nextFloat() - 0.5f) * 28f
                p.vy = -18f - rng.nextFloat() * 24f
                p.life = 0.9f
                p.decay = 2.0f + rng.nextFloat() * 0.6f
                p.size = 10f + rng.nextFloat() * 6f
                p.rot = 0f
                p.rotSpeed = 0f
                p.color = color
                p.kind = KIND_TRAIL
                return
            }
        }
    }

    fun renderFrame(canvas: Canvas, frameTimeNanos: Long) {
        val W = if (widthPx > 0f) widthPx else canvas.width.toFloat()
        val H = if (heightPx > 0f) heightPx else canvas.height.toFloat()
        if (W <= 0f || H <= 0f) return

        if (lastFrameNanos == 0L) lastFrameNanos = frameTimeNanos
        val rawDt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = frameTimeNanos
        val dt = rawDt.coerceIn(0.001f, 0.045f)
        val t = (frameTimeNanos / 1_000_000_000.0).toFloat()

        if (wakeOverrideTimer > 0f) wakeOverrideTimer = max(0f, wakeOverrideTimer - dt)
        if (previewSleepTimer > 0f) previewSleepTimer = max(0f, previewSleepTimer - dt)
        if (rubHeartCooldown > 0f) rubHeartCooldown = max(0f, rubHeartCooldown - dt)
        if (trailCooldown > 0f) trailCooldown = max(0f, trailCooldown - dt)
        val sleeping = isCurrentlySleeping()

        val baseSpan = if (W > H) min(W * 0.34f, H * 0.44f) else min(W, H) * 0.50f
        val targetR = baseSpan * (if (sleeping) 0.40f else 0.50f) * sizeScale
        orbiR = damp(orbiR, targetR, 6f, dt)

        val homeX = W * 0.5f
        val homeY = H * posY
        val floatFreq = if (sleeping) 1.4f else 2.25f * getEnergyMultiplier()
        val floatAmp = if (sleeping) 4f else 9f
        val floatOffset = sin(t * floatFreq) * floatAmp

        orbiVy += 1080f * dt
        orbiY += orbiVy * dt
        if (orbiY >= homeY + floatOffset) {
            if (orbiVy > 130f) {
                squashX = 1.18f
                squashY = 0.84f
                if (orbiVy > 320f) {
                    spawnRipple(orbiX, homeY + orbiR * 0.92f, 0x99FFFFFF.toInt(), false)
                }
            }
            orbiY = homeY + floatOffset
            orbiVy = 0f
        }
        orbiX = damp(orbiX, homeX, 8f, dt)
        squashX = damp(squashX, 1f, 9f, dt)
        squashY = damp(squashY, 1f, 9f, dt)
        tiltDeg = damp(tiltDeg, targetTiltDeg, 8f, dt)

        if (spinTimer > 0f) spinTimer = max(0f, spinTimer - dt)

        if (moodTimer > 0f) {
            moodTimer -= dt
            if (moodTimer <= 0f) mood = "idle"
        }

        if (lookHoldTimer > 0f) {
            lookHoldTimer -= dt
        } else {
            targetLookX = damp(targetLookX, 0f, 2.5f, dt)
            targetLookY = damp(targetLookY, 0f, 2.5f, dt)
        }
        lookX = damp(lookX, targetLookX, 7.5f, dt)
        lookY = damp(lookY, targetLookY, 7.5f, dt)

        blinkTimer -= dt
        if (blinkTimer <= 0f) {
            if (!isBlinking) {
                isBlinking = true
                blinkTimer = 0.13f
            } else {
                isBlinking = false
                blinkTimer = 2.2f + rng.nextFloat() * 3.0f
            }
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
                        targetLookX = (rng.nextFloat() - 0.5f) * 1.6f
                        targetLookY = (rng.nextFloat() - 0.5f) * 1.1f
                        lookHoldTimer = 1.6f
                    }
                    roll < 0.75f -> {
                        val autoMoods = arrayOf("happy", "wink", "love", "silly")
                        setMood(autoMoods[rng.nextInt(autoMoods.size)], 1.9f)
                    }
                    else -> {
                        orbiVy = -205f
                        squashX = 0.89f
                        squashY = 1.13f
                    }
                }
            }
        }

        val skyKey = resolveSkyKey()
        drawSky(canvas, W, H, t, dt, skyKey)
        drawBubbles(canvas, W, H, t, dt, skyKey)
        drawRipples(canvas, dt)
        drawPet(canvas, H, t, sleeping)
        drawParticles(canvas, dt)
    }

    private fun drawSky(canvas: Canvas, W: Float, H: Float, t: Float, dt: Float, skyKey: String) {
        if (cachedSkyShader == null || cachedSkyKey != skyKey || cachedSkyH != H) {
            val cols = when (skyKey) {
                "sunrise" -> intArrayOf(0xFFFF7B54.toInt(), 0xFFFFB26B.toInt(), 0xFFFFE5A5.toInt())
                "sunset" -> intArrayOf(0xFF2B124C.toInt(), 0xFFB83B5E.toInt(), 0xFFF08A5D.toInt())
                "night" -> intArrayOf(0xFF040714.toInt(), 0xFF0B1633.toInt(), 0xFF162850.toInt())
                "aurora" -> intArrayOf(0xFF040D14.toInt(), 0xFF0A2E38.toInt(), 0xFF12525E.toInt())
                "pastel" -> intArrayOf(0xFFFAD0E4.toInt(), 0xFFE5CCFF.toInt(), 0xFFC8E4FF.toInt())
                else -> intArrayOf(0xFF1A8FE3.toInt(), 0xFF56CCF2.toInt(), 0xFFBEF2FA.toInt())
            }
            cachedSkyShader = LinearGradient(
                0f, 0f, 0f, H,
                cols,
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            cachedSkyKey = skyKey
            cachedSkyH = H
        }

        fillPaint.shader = cachedSkyShader
        fillPaint.alpha = 255
        canvas.drawRect(0f, 0f, W, H, fillPaint)
        fillPaint.shader = null

        when (skyKey) {
            "night" -> {
                // STARS ONLY IN NIGHT MODE!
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

                // Shooting star
                val cycle = (t * 0.12f) % 1f
                if (cycle < 0.12f) {
                    val sp = cycle / 0.12f
                    val sx = W * (0.86f - sp * 0.56f)
                    val sy = H * (0.08f + sp * 0.22f)
                    strokePaint.color = 0xCCFFFFFF.toInt()
                    strokePaint.strokeWidth = 2.6f
                    canvas.drawLine(sx, sy, sx + 68f, sy - 26f, strokePaint)
                    strokePaint.color = 0x44FFFFFF
                    strokePaint.strokeWidth = 1.4f
                    canvas.drawLine(sx + 68f, sy - 26f, sx + 115f, sy - 44f, strokePaint)
                    fillPaint.color = Color.WHITE
                    canvas.drawCircle(sx, sy, 3.2f, fillPaint)
                }

                // Upgraded textured Moon with atmospheric halo & craters
                drawMoon(canvas, W * 0.78f, H * 0.165f, min(W, H) * 0.068f)
            }

            "sunrise" -> {
                drawSun(canvas, W * 0.78f, H * 0.26f, min(W, H) * 0.072f, 0xFFFFE6A7.toInt())
                drawClouds(canvas, W, H, t, 0x4DFFE8D6)
                // Warm rising golden pollen motes (NO stars)
                drawSkyMotes(canvas, W, H, t, dt, 0xFFFFE599.toInt(), rising = true, petalMode = false)
            }

            "sunset" -> {
                drawSun(canvas, W * 0.78f, H * 0.27f, min(W, H) * 0.075f, 0xFFFFC178.toInt())
                drawClouds(canvas, W, H, t, 0x40FFB085)
                drawDistantBirds(canvas, W, H, t, dt, 0x662B124C)
                // Warm amber firefly dust (NO stars)
                drawSkyMotes(canvas, W, H, t, dt, 0xFFFFD166.toInt(), rising = true, petalMode = false)
            }

            "aurora" -> {
                // Soft gradient northern light curtains (classic glow blend, NO stars!)
                if (cachedAuroraH != H || cachedAuroraGrad1 == null) {
                    cachedAuroraH = H
                    cachedAuroraGrad1 = LinearGradient(
                        0f, H * 0.06f, 0f, H * 0.52f,
                        intArrayOf(0x0034D399, 0x5534D399, 0x2234D399, 0x0034D399),
                        floatArrayOf(0f, 0.35f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    cachedAuroraGrad2 = LinearGradient(
                        0f, H * 0.10f, 0f, H * 0.56f,
                        intArrayOf(0x0038BDF8, 0x4E38BDF8, 0x1E2DD4BF, 0x0038BDF8),
                        floatArrayOf(0f, 0.40f, 0.75f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    cachedAuroraGrad3 = LinearGradient(
                        0f, H * 0.12f, 0f, H * 0.58f,
                        intArrayOf(0x00818CF8, 0x45818CF8, 0x18A855F7, 0x00818CF8),
                        floatArrayOf(0f, 0.38f, 0.76f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                for (i in 0..2) {
                    fillPaint.shader = when (i) {
                        0 -> cachedAuroraGrad1
                        1 -> cachedAuroraGrad2
                        else -> cachedAuroraGrad3
                    }
                    tempPath.reset()
                    tempPath.moveTo(0f, H * (0.18f + i * 0.055f))
                    tempPath.cubicTo(
                        W * 0.34f, H * (0.06f + sin(t * 0.65f + i * 1.1f) * 0.055f),
                        W * 0.68f, H * (0.30f + cos(t * 0.52f + i * 1.1f) * 0.055f),
                        W, H * (0.16f + i * 0.050f)
                    )
                    tempPath.lineTo(W, H * 0.56f)
                    tempPath.lineTo(0f, H * 0.56f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                }
                fillPaint.shader = null
                drawSkyMotes(canvas, W, H, t, dt, 0xFF99F6E4.toInt(), rising = false, petalMode = false)
            }

            "pastel" -> {
                drawSun(canvas, W * 0.78f, H * 0.16f, min(W, H) * 0.062f, 0xF0FFF8E7.toInt())
                drawClouds(canvas, W, H, t, 0x66FFFFFF)
                // Tumbling cherry blossom petals (NO stars)
                drawSkyMotes(canvas, W, H, t, dt, 0xFFFF99C8.toInt(), rising = false, petalMode = true)
            }

            else -> { // day
                drawSun(canvas, W * 0.78f, H * 0.15f, min(W, H) * 0.068f, 0xF5FFEC99.toInt())
                drawClouds(canvas, W, H, t, 0x66FFFFFF)
                drawDistantBirds(canvas, W, H, t, dt, 0x55183A63)
                // Light sunlit floating breeze motes (NO stars)
                drawSkyMotes(canvas, W, H, t, dt, 0xFFFFFFFF.toInt(), rising = false, petalMode = false)
            }
        }

        if (showSkyline) {
            val isDark = skyKey == "night" || skyKey == "aurora" || skyKey == "sunset"
            if (cachedHorizonH != H || cachedHorizonKey != skyKey || cachedHorizonShader == null) {
                cachedHorizonH = H
                cachedHorizonKey = skyKey
                val glowCol = when (skyKey) {
                    "night" -> 0x3638BDF8
                    "aurora" -> 0x362DD4BF
                    "sunset" -> 0x44FF9F6E
                    "sunrise" -> 0x44FFE082
                    "pastel" -> 0x3DFFFFFF
                    else -> 0x26FFFFFF
                }
                cachedHorizonShader = LinearGradient(
                    0f, H * 0.72f, 0f, H,
                    intArrayOf(0x00000000, glowCol),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            fillPaint.shader = cachedHorizonShader
            canvas.drawRect(0f, H * 0.72f, W, H, fillPaint)
            fillPaint.shader = null

            val bldgColor = if (isDark) 0xE60A1124.toInt() else 0x5218345C
            val baseH = H * 0.105f
            val bw = W / skylineBlocks.size.toFloat()

            for (idx in skylineBlocks.indices) {
                val b = skylineBlocks[idx]
                val x = idx * bw
                val h = baseH * (0.65f + b.h * 4.2f)
                fillPaint.color = bldgColor
                canvas.drawRect(x - 1f, H - h, x + bw + 1f, H, fillPaint)

                if (isDark) {
                    if (b.h >= 0.15f) {
                        val pulse = 0.45f + 0.55f * sin(t * 2.6f + idx)
                        val bx = x + bw * 0.5f
                        strokePaint.color = bldgColor
                        strokePaint.strokeWidth = 2.2f
                        canvas.drawLine(bx, H - h, bx, H - h - 16f, strokePaint)
                        fillPaint.color = Color.argb((pulse * 220f).toInt(), 255, 107, 129)
                        canvas.drawCircle(bx, H - h - 18f, 3.2f, fillPaint)
                    }
                    for (wi in b.win.indices) {
                        if (b.win[wi] == 1) {
                            val wx = x + bw * 0.28f + (wi % 2) * (bw * 0.32f)
                            val wy = H - h + 16f + (wi / 2) * 18f
                            if (wy < H - 10f) {
                                val litAlpha = if ((idx + wi) % 3 == 0) {
                                    (85 + 65 * (0.5f + 0.5f * sin(t * 1.4f + idx + wi))).toInt()
                                } else {
                                    122
                                }
                                fillPaint.color = Color.argb(litAlpha, 255, 224, 130)
                                canvas.drawRect(wx, wy, wx + 6f, wy + 9f, fillPaint)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun drawMoon(canvas: Canvas, mx: Float, my: Float, radius: Float) {
        canvas.save()
        canvas.translate(mx, my)
        val haloScale = (radius * (if (uiStyle == "classic") 3.0f else 2.85f)) / 100f
        canvas.scale(haloScale, haloScale)
        fillPaint.shader = if (uiStyle == "modern") moonHaloShader else moonClassicHaloShader
        canvas.drawCircle(0f, 0f, 100f, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        canvas.save()
        canvas.translate(mx, my)
        val bodyScale = radius / 45f
        canvas.scale(bodyScale, bodyScale)

        if (uiStyle == "classic") {
            fillPaint.color = 0xFFFFF9D6.toInt()
            canvas.drawCircle(0f, 0f, 45f, fillPaint)
            fillPaint.color = 0x18D6C39A
            canvas.drawCircle(12f, 10f, 9f, fillPaint)
            canvas.drawCircle(-14f, -10f, 7f, fillPaint)
        } else {
            fillPaint.shader = if (uiStyle == "modern") moonBodyShader else moonHybridBodyShader
            canvas.drawCircle(0f, 0f, 45f, fillPaint)
            fillPaint.shader = null

            val craters = arrayOf(
                floatArrayOf(-14f, -12f, 9f),
                floatArrayOf(14f, -16f, 6.5f),
                floatArrayOf(10f, 11f, 11f),
                floatArrayOf(-18f, 16f, 5.5f),
                floatArrayOf(-2f, 2f, 5f),
                floatArrayOf(22f, -1f, 4.5f)
            )
            for (c in craters) {
                fillPaint.color = if (uiStyle == "modern") 0x267C8CA8 else 0x1C8D8E9E
                canvas.drawCircle(c[0], c[1], c[2], fillPaint)
                strokePaint.color = 0x35FFFFFF
                strokePaint.strokeWidth = 1.2f
                tempRect.set(c[0] - c[2], c[1] - c[2], c[0] + c[2], c[1] + c[2])
                canvas.drawArc(tempRect, -40f, 110f, false, strokePaint)
            }
            strokePaint.color = 0x80FFFFFF.toInt()
            strokePaint.strokeWidth = 1.8f
            tempRect.set(-44.5f, -44.5f, 44.5f, 44.5f)
            canvas.drawArc(tempRect, -170f, 120f, false, strokePaint)
        }
        canvas.restore()
    }

    private fun drawSun(canvas: Canvas, sx: Float, sy: Float, radius: Float, coreColor: Int) {
        canvas.save()
        canvas.translate(sx, sy)
        val hs = (radius * 2.5f) / 100f
        canvas.scale(hs, hs)
        fillPaint.shader = sunHaloShader
        canvas.drawCircle(0f, 0f, 100f, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        fillPaint.color = coreColor
        canvas.drawCircle(sx, sy, radius, fillPaint)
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

    private fun drawDistantBirds(canvas: Canvas, W: Float, H: Float, t: Float, dt: Float, birdColor: Int) {
        strokePaint.color = birdColor
        strokePaint.strokeWidth = 2.4f
        for (b in distantBirds) {
            b.x += b.speed * dt
            if (b.x > 1.15f) b.x = -0.15f
            val bx = b.x * W
            val by = b.y * H + sin(t * 2f + b.flapPhase) * 6f
            val span = 12f * b.scale
            val flap = sin(t * 6.5f + b.flapPhase) * 5.5f * b.scale
            tempPath.reset()
            tempPath.moveTo(bx - span, by - flap)
            tempPath.quadTo(bx - span * 0.45f, by - flap - 3f, bx, by)
            tempPath.quadTo(bx + span * 0.45f, by - flap - 3f, bx + span, by - flap)
            canvas.drawPath(tempPath, strokePaint)
        }
    }

    private fun drawSkyMotes(
        canvas: Canvas,
        W: Float,
        H: Float,
        t: Float,
        dt: Float,
        moteColor: Int,
        rising: Boolean,
        petalMode: Boolean
    ) {
        val baseR = Color.red(moteColor)
        val baseG = Color.green(moteColor)
        val baseB = Color.blue(moteColor)

        for (m in skyMotes) {
            m.x += (m.speedX + sin(t * 0.8f + m.phase) * 0.008f) * dt
            m.y += (if (rising) -m.speedY else m.speedY) * dt
            if (m.y < -0.05f) m.y = 1.05f
            if (m.y > 1.05f) m.y = -0.05f
            if (m.x < -0.05f) m.x = 1.05f
            if (m.x > 1.05f) m.x = -0.05f

            val mx = m.x * W
            val my = m.y * H
            val pulse = 0.42f + 0.58f * (0.5f + 0.5f * sin(t * 2.1f + m.phase))
            fillPaint.color = Color.argb((pulse * (if (petalMode) 195 else 155)).toInt(), baseR, baseG, baseB)

            if (petalMode) {
                canvas.save()
                canvas.translate(mx, my)
                canvas.rotate(m.angle + t * 28f)
                tempRect.set(-m.size * 1.15f, -m.size * 0.58f, m.size * 1.15f, m.size * 0.58f)
                canvas.drawOval(tempRect, fillPaint)
                canvas.restore()
            } else {
                canvas.drawCircle(mx, my, m.size * 0.55f, fillPaint)
            }
        }
    }

    private fun drawBubbles(canvas: Canvas, W: Float, H: Float, t: Float, dt: Float, skyKey: String) {
        val rimColor = when (skyKey) {
            "night" -> 0x45CFE8FF
            "aurora" -> 0x55A7F3D0
            "pastel" -> 0x60FFFFFF
            else -> 0x5CFFFFFF
        }
        val fillMult = if (skyKey == "night") 0.55f else 0.85f

        for (b in bubbles) {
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
            fillPaint.alpha = (b.alpha * fillMult * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(0f, 0f, 100f, fillPaint)
            fillPaint.shader = null
            fillPaint.alpha = 255

            val invStroke = 3.2f / max(0.08f, s)
            strokePaint.color = rimColor
            strokePaint.strokeWidth = invStroke
            canvas.drawCircle(0f, 0f, 98f, strokePaint)

            tempRect.set(-96f, -96f, 96f, 96f)
            strokePaint.color = 0x48F9A8D4
            strokePaint.strokeWidth = invStroke * 1.15f
            canvas.drawArc(tempRect, 20f, 75f, false, strokePaint)
            strokePaint.color = 0x4867E8F9
            canvas.drawArc(tempRect, 200f, 65f, false, strokePaint)

            fillPaint.color = 0xBBFFFFFF.toInt()
            canvas.drawCircle(-34f, -36f, 16f, fillPaint)
            canvas.drawCircle(-14f, -52f, 6.5f, fillPaint)
            canvas.restore()
        }
    }

    private fun drawRipples(canvas: Canvas, dt: Float) {
        for (rip in ripplePool) {
            if (!rip.active) continue
            rip.life -= dt * (if (rip.isDouble) 1.55f else 1.85f)
            if (rip.life <= 0f) {
                rip.active = false
                continue
            }
            val prog = 1f - rip.life
            val eased = 1f - (1f - prog) * (1f - prog)
            val rad = 16f + eased * rip.maxRadius
            val alpha = (rip.life * rip.life * 210f).toInt().coerceIn(0, 255)

            strokePaint.color = Color.argb(alpha, Color.red(rip.color), Color.green(rip.color), Color.blue(rip.color))
            strokePaint.strokeWidth = 2.5f + rip.life * 5.5f
            canvas.drawCircle(rip.x, rip.y, rad, strokePaint)

            if (rip.isDouble && eased > 0.14f) {
                val innerRad = (eased - 0.14f) * rip.maxRadius * 0.85f
                strokePaint.color = Color.argb((alpha * 0.65f).toInt(), 255, 255, 255)
                strokePaint.strokeWidth = 2f + rip.life * 3f
                canvas.drawCircle(rip.x, rip.y, innerRad, strokePaint)
            }
        }
    }

    private fun drawPet(canvas: Canvas, H: Float, t: Float, sleeping: Boolean) {
        val pal = getPalette()
        ensurePaletteShaders(pal)

        val cx = orbiX
        val cy = orbiY
        val r = orbiR
        val scale = r / REF_R
        val lx = lookX * 16f
        val ly = lookY * 13f

        // Ground shadow (reuses shadowShader!)
        val shadowY = cy + r * 1.24f
        val jumpLift = max(0f, (H * posY) - cy)
        val shadowScale = max(0.18f, (0.76f - min(0.28f, jumpLift * 0.0025f)) * scale)
        canvas.save()
        canvas.translate(cx, shadowY)
        canvas.scale(shadowScale, shadowScale * 0.24f)
        fillPaint.shader = shadowShader
        canvas.drawCircle(0f, 0f, REF_R, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        // Ambient Breathing Aura Halo behind companion (v4.3.6 Hybrid FX)
        if (auraGlow) {
            val auraPulse = 1f + sin(t * 2.1f) * 0.06f
            canvas.save()
            canvas.translate(cx, cy)
            canvas.scale(scale * auraPulse, scale * auraPulse)
            fillPaint.shader = cachedAuraShader
            canvas.drawCircle(0f, 0f, 175f, fillPaint)
            fillPaint.shader = null
            canvas.rotate(t * 18f)
            strokePaint.color = Color.argb(65, Color.red(pal.light), Color.green(pal.light), Color.blue(pal.light))
            strokePaint.strokeWidth = 2.4f
            tempRect.set(-134f, -134f, 134f, 134f)
            canvas.drawArc(tempRect, 15f, 62f, false, strokePaint)
            canvas.drawArc(tempRect, 195f, 62f, false, strokePaint)
            canvas.restore()
        }

        // Main Pet coordinate system (normalized r = 100f!)
        canvas.save()
        canvas.translate(cx, cy)

        if (spinTimer > 0f) {
            val rawP = 1f - (spinTimer / spinTotal)
            val eased = if (rawP < 0.5f) 2f * rawP * rawP else 1f - (-2f * rawP + 2f).let { it * it } / 2f
            canvas.rotate(eased * 360f)
        } else {
            canvas.rotate(lookX * 4.2f + tiltDeg)
        }
        canvas.scale(scale * squashX, scale * squashY)

        drawBackFeatures(canvas, petType, pal, t)
        drawBodySilhouette(canvas, petType, pal)
        drawFaceMarkings(canvas, petType, pal, lx, ly)

        // Rosy cheeks
        fillPaint.color = pal.cheek
        fillPaint.alpha = if (mood == "love" || gender == "female") 148 else 88
        tempRect.set(-60f + lx, 7f + ly, -28f + lx, 25f + ly)
        canvas.drawOval(tempRect, fillPaint)
        tempRect.set(28f + lx, 7f + ly, 60f + lx, 25f + ly)
        canvas.drawOval(tempRect, fillPaint)
        fillPaint.alpha = 255

        drawEyesAndBrows(canvas, petType, pal, lx, ly, sleeping)
        drawMouthAndSnout(canvas, petType, pal, lx, ly, sleeping)
        drawFrontDetails(canvas, petType, pal, lx, ly)

        val activeAcc = resolveAccessory(sleeping)
        drawAccessory(canvas, activeAcc, lx, ly, t)

        canvas.restore()
    }

    private fun drawBackFeatures(canvas: Canvas, pet: String, pal: PetPalette, t: Float) {
        val wiggle = sin(t * (if (mood == "happy" || mood == "love") 10f else 3.5f)) * 7f
        when (pet) {
            "dog" -> {
                // Wagging happy puppy tail peeking behind right side
                canvas.save()
                canvas.translate(72f, 44f)
                canvas.rotate(24f + wiggle * 1.4f)
                fillPaint.color = pal.dark
                tempPath.reset()
                tempPath.moveTo(0f, -8f)
                tempPath.cubicTo(36f, -34f, 66f, -22f, 52f, 6f)
                tempPath.cubicTo(38f, 22f, 12f, 12f, 0f, 8f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.color = pal.belly
                canvas.drawCircle(44f, -10f, 10f, fillPaint)
                canvas.restore()

                // Adorable drooping floppy puppy ears
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 86f, -28f)
                    canvas.rotate(side * (16f + wiggle * 0.4f))
                    fillPaint.color = pal.dark
                    tempPath.reset()
                    tempPath.moveTo(-side * 16f, -16f)
                    tempPath.cubicTo(side * 22f, -30f, side * 36f, 24f, side * 14f, 66f)
                    tempPath.cubicTo(0f, 82f, -side * 24f, 52f, -side * 14f, 10f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    canvas.restore()
                }
            }

            "cat" -> {
                // Graceful S-curved swishing kitty tail
                canvas.save()
                canvas.translate(-68f, 52f)
                canvas.rotate(-12f + sin(t * 2.8f) * 8f)
                strokePaint.color = pal.dark
                strokePaint.strokeWidth = 21f
                tempPath.reset()
                tempPath.moveTo(0f, 0f)
                tempPath.cubicTo(-48f, -12f, -72f, -74f, -36f, -92f)
                canvas.drawPath(tempPath, strokePaint)
                strokePaint.color = pal.main
                strokePaint.strokeWidth = 14f
                canvas.drawPath(tempPath, strokePaint)
                fillPaint.color = pal.belly
                canvas.drawCircle(-36f, -92f, 8f, fillPaint)
                canvas.restore()

                // Tall pointed sleek kitty ears with fluffy pink inner ear
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 54f, -64f)
                    canvas.rotate(side * (15f + wiggle * 0.25f))
                    fillPaint.color = pal.dark
                    tempPath.reset()
                    tempPath.moveTo(-29f, 22f)
                    tempPath.quadTo(0f, -68f, 29f, 22f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)

                    fillPaint.color = pal.main
                    tempPath.reset()
                    tempPath.moveTo(-24f, 18f)
                    tempPath.quadTo(0f, -56f, 24f, 18f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)

                    fillPaint.color = 0xFFFF9EB5.toInt()
                    tempPath.reset()
                    tempPath.moveTo(-14f, 14f)
                    tempPath.quadTo(0f, -32f, 14f, 14f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    canvas.restore()
                }
            }

            "fox" -> {
                // Big fluffy white-tipped fox tail curving behind
                canvas.save()
                canvas.translate(64f, 44f)
                canvas.rotate(18f + sin(t * 2.6f) * 6f)
                fillPaint.color = pal.main
                tempPath.reset()
                tempPath.moveTo(0f, 8f)
                tempPath.cubicTo(48f, -18f, 74f, -72f, 44f, -94f)
                tempPath.cubicTo(16f, -68f, 4f, -24f, 0f, 8f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.color = 0xFFFFF6EE.toInt()
                canvas.drawCircle(44f, -80f, 18f, fillPaint)
                canvas.restore()

                // Tall black-tipped fox ears
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 54f, -66f)
                    canvas.rotate(side * (16f + wiggle * 0.25f))
                    fillPaint.color = pal.main
                    tempPath.reset()
                    tempPath.moveTo(-28f, 22f)
                    tempPath.lineTo(0f, -58f)
                    tempPath.lineTo(28f, 22f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    // Charcoal tips
                    fillPaint.color = 0xFF231F20.toInt()
                    tempPath.reset()
                    tempPath.moveTo(-12f, -22f)
                    tempPath.lineTo(0f, -58f)
                    tempPath.lineTo(12f, -22f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    fillPaint.color = 0xFFFFF6EE.toInt()
                    tempPath.reset()
                    tempPath.moveTo(-13f, 14f)
                    tempPath.lineTo(0f, -20f)
                    tempPath.lineTo(13f, 14f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    canvas.restore()
                }
            }

            "bunny" -> {
                // Fluffy cotton tail peek
                fillPaint.color = Color.WHITE
                canvas.drawCircle(76f, 62f, 20f, fillPaint)
                // Tall bunny ears (right ear cute tilted flop!)
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 34f, -80f)
                    canvas.rotate(if (side == 1) 18f + wiggle * 0.5f else -7f - wiggle * 0.3f)
                    fillPaint.color = pal.main
                    tempRect.set(-18f, -92f, 18f, 12f)
                    canvas.drawOval(tempRect, fillPaint)
                    fillPaint.color = 0xFFFFACC7.toInt()
                    tempRect.set(-9f, -74f, 9f, -4f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }

            "bear", "panda" -> {
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = if (pet == "panda") 0xFF1E2430.toInt() else pal.dark
                    canvas.drawCircle(side * 66f, -66f, 29f, fillPaint)
                    if (pet == "bear") {
                        fillPaint.color = pal.belly
                        canvas.drawCircle(side * 66f, -66f, 16f, fillPaint)
                    }
                }
            }

            "bird" -> {
                // Cute fanned tail feathers peeking behind
                fillPaint.color = pal.dark
                for (ang in floatArrayOf(-18f, 0f, 18f)) {
                    canvas.save()
                    canvas.translate(70f, 44f)
                    canvas.rotate(35f + ang + sin(t * 4f) * 4f)
                    tempRect.set(-10f, -24f, 10f, 24f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
                // Cute 3-feather head crest tuft
                for (ang in floatArrayOf(-24f, -6f, 14f)) {
                    canvas.save()
                    canvas.translate(0f, -96f)
                    canvas.rotate(ang + sin(t * 3.8f) * 4f)
                    fillPaint.color = pal.dark
                    tempRect.set(-8f, -26f, 8f, 10f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
                // Flapping rounded bird wings
                val wingFlap = sin(t * (if (mood == "happy") 14f else 5.2f)) * 14f
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 90f, 14f)
                    canvas.rotate(side * (26f + wingFlap))
                    fillPaint.color = pal.dark
                    tempPath.reset()
                    tempPath.moveTo(0f, -28f)
                    tempPath.cubicTo(side * 34f, -10f, side * 32f, 34f, side * 6f, 44f)
                    tempPath.cubicTo(-side * 10f, 32f, -side * 12f, -10f, 0f, -28f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    canvas.restore()
                }
            }

            "penguin" -> {
                fillPaint.color = pal.dark
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 88f, 10f)
                    canvas.rotate(side * (24f + sin(t * 5f) * 8f))
                    tempRect.set(-16f, -44f, 16f, 38f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }

            "frog" -> {
                fillPaint.color = pal.main
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawCircle(side * 46f, -72f, 30f, fillPaint)
                }
            }

            "alien" -> {
                // Upgraded flexible glowing twin antennae matching Alien's active skin palette!
                val pulse = 0.65f + 0.35f * sin(t * 4.5f)
                for (side in intArrayOf(-1, 1)) {
                    val sway = sin(t * 3.8f + side) * 7f
                    val tipX = side * 48f + sway
                    val tipY = -132f

                    strokePaint.color = pal.dark
                    strokePaint.strokeWidth = 6.5f
                    tempPath.reset()
                    tempPath.moveTo(side * 24f, -86f)
                    tempPath.quadTo(side * 32f, -116f, tipX, tipY)
                    canvas.drawPath(tempPath, strokePaint)

                    // Outer pulsing halo matching skin color!
                    canvas.save()
                    canvas.translate(tipX, tipY)
                    val hs = 0.85f + pulse * 0.45f
                    canvas.scale(hs, hs)
                    fillPaint.shader = cachedAlienHaloShader
                    canvas.drawCircle(0f, 0f, 36f, fillPaint)
                    fillPaint.shader = null
                    canvas.restore()

                    // Bright luminous matching bulb
                    canvas.save()
                    canvas.translate(tipX, tipY)
                    fillPaint.shader = cachedAlienBulbShader
                    canvas.drawCircle(0f, 0f, 14f, fillPaint)
                    fillPaint.shader = null
                    canvas.restore()
                }
            }
        }
    }

    private fun drawBodySilhouette(canvas: Canvas, pet: String, pal: PetPalette) {
        fillPaint.shader = cachedBodyShader
        val effectivePet = if (uiStyle == "classic" && (pet == "dog" || pet == "cat" || pet == "bird")) "orbi" else pet
        when (effectivePet) {
            "dog" -> {
                // Slightly wider lower-cheek cute puppy silhouette
                tempPath.reset()
                tempPath.moveTo(0f, -94f)
                tempPath.cubicTo(72f, -94f, 100f, -38f, 106f, 22f)
                tempPath.cubicTo(110f, 76f, 64f, 102f, 0f, 102f)
                tempPath.cubicTo(-64f, 102f, -110f, 76f, -106f, 22f)
                tempPath.cubicTo(-100f, -38f, -72f, -94f, 0f, -94f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "cat" -> {
                // Wider soft cheek-tuft kitty silhouette
                tempPath.reset()
                tempPath.moveTo(0f, -92f)
                tempPath.cubicTo(68f, -92f, 102f, -40f, 106f, 14f)
                tempPath.cubicTo(110f, 62f, 68f, 98f, 0f, 98f)
                tempPath.cubicTo(-68f, 98f, -110f, 62f, -106f, 14f)
                tempPath.cubicTo(-102f, -40f, -68f, -92f, 0f, -92f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "fox" -> {
                // Cheek-fluff spikes on sides for sharp fox silhouette
                tempPath.reset()
                tempPath.moveTo(0f, -92f)
                tempPath.cubicTo(62f, -92f, 94f, -38f, 96f, 4f)
                tempPath.lineTo(118f, 18f)
                tempPath.lineTo(94f, 34f)
                tempPath.lineTo(110f, 52f)
                tempPath.cubicTo(82f, 84f, 42f, 100f, 0f, 100f)
                tempPath.cubicTo(-42f, 100f, -82f, 84f, -110f, 52f)
                tempPath.lineTo(-94f, 34f)
                tempPath.lineTo(-118f, 18f)
                tempPath.lineTo(-96f, 4f)
                tempPath.cubicTo(-94f, -38f, -62f, -92f, 0f, -92f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "frog" -> {
                // Wide squat frog body
                tempRect.set(-112f, -80f, 112f, 96f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "penguin" -> {
                // Sleek tall egg oval
                tempRect.set(-88f, -104f, 88f, 102f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "bird" -> {
                // Cute plump songbird pear shape
                tempPath.reset()
                tempPath.moveTo(0f, -98f)
                tempPath.cubicTo(58f, -98f, 92f, -44f, 96f, 18f)
                tempPath.cubicTo(100f, 74f, 58f, 104f, 0f, 104f)
                tempPath.cubicTo(-58f, 104f, -100f, 74f, -96f, 18f)
                tempPath.cubicTo(-92f, -44f, -58f, -98f, 0f, -98f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "alien" -> {
                // Classic sleek teardrop alien cranium
                tempPath.reset()
                tempPath.moveTo(0f, -100f)
                tempPath.cubicTo(78f, -100f, 104f, -40f, 94f, 24f)
                tempPath.cubicTo(82f, 78f, 38f, 108f, 0f, 108f)
                tempPath.cubicTo(-38f, 108f, -82f, 78f, -94f, 24f)
                tempPath.cubicTo(-104f, -40f, -78f, -100f, 0f, -100f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "bunny" -> {
                tempRect.set(-96f, -92f, 96f, 102f)
                canvas.drawOval(tempRect, fillPaint)
            }
            else -> {
                // Signature glossy Orbi / Panda / Bear sphere
                canvas.drawCircle(0f, 0f, 100f, fillPaint)
            }
        }
        fillPaint.shader = null

        // Glossy top rim highlight
        strokePaint.color = 0x48FFFFFF
        strokePaint.strokeWidth = 3.2f
        tempRect.set(-88f, -88f, 88f, 88f)
        canvas.drawArc(tempRect, -150f, 120f, false, strokePaint)

        // Classic kawaii jelly-gloss forehead sheen (strongest in Classic & Hybrid modes!)
        if (uiStyle != "modern") {
            canvas.save()
            canvas.translate(-34f, -54f)
            canvas.rotate(-28f)
            fillPaint.color = if (uiStyle == "classic") 0x4AFFFFFF else 0x34FFFFFF
            tempRect.set(-24f, -11f, 24f, 11f)
            canvas.drawOval(tempRect, fillPaint)
            fillPaint.color = 0x2CFFFFFF
            canvas.drawCircle(30f, 8f, 5.5f, fillPaint)
            canvas.restore()
        }

        // Signature Orbi floating soft aura ring
        if (pet == "orbi") {
            strokePaint.color = 0x35FFFFFF
            strokePaint.strokeWidth = 2.5f
            tempRect.set(-64f, -118f, 64f, -98f)
            canvas.drawOval(tempRect, strokePaint)
        }
    }

    private fun drawFaceMarkings(canvas: Canvas, pet: String, pal: PetPalette, lx: Float, ly: Float) {
        when (pet) {
            "cat" -> {
                // Subtle tabby forehead stripes
                strokePaint.color = pal.dark
                strokePaint.alpha = 115
                strokePaint.strokeWidth = 6f
                canvas.drawLine(lx * 0.4f, -78f, lx * 0.4f, -54f, strokePaint)
                canvas.drawLine(-20f + lx * 0.4f, -74f, -15f + lx * 0.4f, -56f, strokePaint)
                canvas.drawLine(20f + lx * 0.4f, -74f, 15f + lx * 0.4f, -56f, strokePaint)
                strokePaint.alpha = 255
            }
            "dog" -> {
                // Cream puppy muzzle pad
                fillPaint.color = pal.belly
                tempRect.set(lx - 44f, ly + 2f, lx + 44f, ly + 60f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "fox" -> {
                // Distinct white fox lower-face mask
                fillPaint.color = pal.belly
                tempPath.reset()
                tempPath.moveTo(lx, ly - 4f)
                tempPath.cubicTo(lx + 42f, ly + 4f, lx + 92f, ly + 24f, lx + 82f, ly + 56f)
                tempPath.cubicTo(lx + 44f, ly + 86f, lx - 44f, ly + 86f, lx - 82f, ly + 56f)
                tempPath.cubicTo(lx - 92f, ly + 24f, lx - 42f, ly + 4f, lx, ly - 4f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "panda" -> {
                // Classic angled black eye patches + belly band
                fillPaint.color = 0xFF1E2430.toInt()
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 34f + lx, -6f + ly)
                    canvas.rotate(side * -16f)
                    tempRect.set(-24f, -19f, 24f, 19f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "penguin" -> {
                fillPaint.color = pal.belly
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawCircle(side * 28f + lx, -8f + ly, 31f, fillPaint)
                }
                tempRect.set(lx - 52f, ly - 6f, lx + 52f, ly + 84f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "bird" -> {
                fillPaint.color = pal.belly
                tempRect.set(lx - 56f, ly + 10f, lx + 56f, ly + 86f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "bear" -> {
                fillPaint.color = pal.belly
                tempRect.set(lx - 38f, ly + 2f, lx + 38f, ly + 56f)
                canvas.drawOval(tempRect, fillPaint)
            }
        }
    }

    private fun drawEyesAndBrows(
        canvas: Canvas,
        pet: String,
        pal: PetPalette,
        lx: Float,
        ly: Float,
        sleeping: Boolean
    ) {
        val eyeSpacing = if (pet == "frog") 44f else if (pet == "alien") 38f else 33f
        val eyeY = (if (pet == "frog") -68f else -8f) + ly
        val eyeR = when {
            pet == "alien" -> 21f
            vibe == "cute" -> 17.5f
            vibe == "mature" -> 14.5f
            else -> 16.5f
        }

        for (side in intArrayOf(-1, 1)) {
            val ex = side * eyeSpacing + lx

            // Eyebrow (cute puppy spots for Dog!)
            if (pet == "dog") {
                fillPaint.color = pal.dark
                tempRect.set(ex - 9f, eyeY - eyeR * 1.65f - 4f, ex + 9f, eyeY - eyeR * 1.65f + 4f)
                canvas.drawOval(tempRect, fillPaint)
            } else if (pet != "alien") {
                strokePaint.color = 0xFF2A1E17.toInt()
                strokePaint.strokeWidth = if (gender == "male") 5f else 3.2f
                val browY = eyeY - eyeR * 1.38f
                if (vibe == "mature") {
                    canvas.drawLine(ex - 12f, browY, ex + 12f, browY, strokePaint)
                } else {
                    tempPath.reset()
                    tempPath.moveTo(ex - 11f, browY + 3f)
                    tempPath.quadTo(ex, browY - 5f, ex + 11f, browY + 3f)
                    canvas.drawPath(tempPath, strokePaint)
                }
            }

            if (sleeping || isBlinking) {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = 4f
                val arcR = eyeR * 0.72f
                tempRect.set(ex - arcR, eyeY - arcR, ex + arcR, eyeY + arcR)
                canvas.drawArc(tempRect, 27f, 126f, false, strokePaint)
                continue
            }

            if (mood == "happy" || (mood == "wink" && side == 1)) {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = 4.6f
                val arcR = eyeR * 0.76f
                val cyArc = eyeY + eyeR * 0.25f
                tempRect.set(ex - arcR, cyArc - arcR, ex + arcR, cyArc + arcR)
                canvas.drawArc(tempRect, 207f, 126f, false, strokePaint)
                continue
            }

            if (mood == "love") {
                drawHeart(canvas, ex, eyeY, eyeR * 0.98f, 0xFFFF3B6B.toInt())
                continue
            }

            if (pet == "alien") {
                // Sleek slanted cosmic alien almond eyes
                canvas.save()
                canvas.translate(ex, eyeY)
                canvas.rotate(side * -22f)
                fillPaint.color = 0xFF0F172A.toInt()
                tempRect.set(-eyeR * 0.85f, -eyeR * 1.15f, eyeR * 0.85f, eyeR * 1.15f)
                canvas.drawOval(tempRect, fillPaint)
                // Glowing iris reflection matching alien skin!
                fillPaint.color = pal.light
                canvas.drawCircle(lookX * 4f - 3f, lookY * 4f - 6f, 6.2f, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(lookX * 4f - 4f, lookY * 4f - 8f, 3.2f, fillPaint)
                canvas.drawCircle(lookX * 4f + 5f, lookY * 4f + 7f, 2.2f, fillPaint)
                canvas.restore()
                continue
            }

            // Standard bright sclera
            fillPaint.color = Color.WHITE
            canvas.drawCircle(ex, eyeY, eyeR, fillPaint)

            val pupilShiftX = lookX * eyeR * 0.30f + (if (vibe == "funny") side * 3f else 0f)
            val pupilShiftY = lookY * eyeR * 0.30f
            fillPaint.color = 0xFF181A20.toInt()
            if (pet == "cat" && vibe == "mature") {
                tempRect.set(
                    ex + pupilShiftX - eyeR * 0.34f,
                    eyeY + pupilShiftY - eyeR * 0.72f,
                    ex + pupilShiftX + eyeR * 0.34f,
                    eyeY + pupilShiftY + eyeR * 0.72f
                )
                canvas.drawOval(tempRect, fillPaint)
            } else {
                canvas.drawCircle(ex + pupilShiftX, eyeY + pupilShiftY, eyeR * 0.65f, fillPaint)
            }

            // Bright dual catchlights
            fillPaint.color = Color.WHITE
            canvas.drawCircle(ex + pupilShiftX - eyeR * 0.22f, eyeY + pupilShiftY - eyeR * 0.24f, eyeR * 0.25f, fillPaint)
            canvas.drawCircle(ex + pupilShiftX + eyeR * 0.20f, eyeY + pupilShiftY + eyeR * 0.19f, eyeR * 0.11f, fillPaint)

            if (vibe == "mature") {
                fillPaint.color = pal.main
                canvas.drawRect(ex - eyeR * 1.05f, eyeY - eyeR * 1.05f, ex + eyeR * 1.05f, eyeY - eyeR * 0.38f, fillPaint)
            }
            if (gender == "female") {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = 2.8f
                canvas.drawLine(
                    ex + side * eyeR * 0.85f, eyeY - eyeR * 0.35f,
                    ex + side * eyeR * 1.28f, eyeY - eyeR * 0.64f,
                    strokePaint
                )
            }
        }
    }

    private fun drawMouthAndSnout(canvas: Canvas, pet: String, pal: PetPalette, lx: Float, ly: Float, sleeping: Boolean) {
        val mx = lx
        val my = 22f + ly

        if (pet == "bird" || pet == "penguin") {
            // Crisp two-part diamond beak (opens slightly when happy!)
            val openGap = if (mood == "happy" || mood == "surprised") 5f else 0f
            fillPaint.color = 0xFFFF9F1C.toInt()
            tempPath.reset()
            tempPath.moveTo(mx - 14f, my - 4f)
            tempPath.lineTo(mx, my - 15f)
            tempPath.lineTo(mx + 14f, my - 4f)
            tempPath.close()
            canvas.drawPath(tempPath, fillPaint)
            fillPaint.color = 0xFFEA7C0B.toInt()
            tempPath.reset()
            tempPath.moveTo(mx - 11f, my - 2f + openGap)
            tempPath.lineTo(mx, my + 14f + openGap)
            tempPath.lineTo(mx + 11f, my - 2f + openGap)
            tempPath.close()
            canvas.drawPath(tempPath, fillPaint)
            return
        }

        when (pet) {
            "dog" -> {
                // Big glossy puppy nose
                fillPaint.color = 0xFF1E1916.toInt()
                tempPath.reset()
                tempPath.moveTo(mx - 13f, my - 11f)
                tempPath.quadTo(mx, my - 17f, mx + 13f, my - 11f)
                tempPath.cubicTo(mx + 14f, my - 2f, mx + 4f, my + 5f, mx, my + 5f)
                tempPath.cubicTo(mx - 4f, my + 5f, mx - 14f, my - 2f, mx - 13f, my - 11f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.color = 0xAAFFFFFF.toInt()
                canvas.drawCircle(mx - 4f, my - 9f, 3.2f, fillPaint)

                strokePaint.color = 0xFF26211E.toInt()
                strokePaint.strokeWidth = 3.8f
                canvas.drawLine(mx, my + 4f, mx, my + 12f, strokePaint)
                if (sleeping) {
                    canvas.drawCircle(mx, my + 18f, 6.5f, strokePaint)
                } else {
                    // Classic double puppy smile + happy pink tongue
                    tempRect.set(mx - 20f, my + 2f, mx, my + 22f)
                    canvas.drawArc(tempRect, 15f, 150f, false, strokePaint)
                    tempRect.set(mx, my + 2f, mx + 20f, my + 22f)
                    canvas.drawArc(tempRect, 15f, 150f, false, strokePaint)
                    if (mood != "surprised") {
                        fillPaint.color = 0xFFFF6B8B.toInt()
                        tempRect.set(mx - 9f, my + 14f, mx + 9f, my + 34f)
                        canvas.drawRoundRect(tempRect, 9f, 9f, fillPaint)
                        strokePaint.color = 0xFFD94B6A.toInt()
                        strokePaint.strokeWidth = 2f
                        canvas.drawLine(mx, my + 16f, mx, my + 28f, strokePaint)
                    }
                }
                return
            }

            "cat" -> {
                // Crisp 3 whiskers each side!
                strokePaint.color = 0xAA26211E.toInt()
                strokePaint.strokeWidth = 2.6f
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawLine(side * 56f + lx, ly + 8f, side * 116f + lx, ly - 4f, strokePaint)
                    canvas.drawLine(side * 58f + lx, ly + 17f, side * 120f + lx, ly + 18f, strokePaint)
                    canvas.drawLine(side * 54f + lx, ly + 26f, side * 112f + lx, ly + 36f, strokePaint)
                }
                // Delicate pink triangular kitty nose
                fillPaint.color = 0xFFFF758F.toInt()
                tempPath.reset()
                tempPath.moveTo(mx - 8f, my - 10f)
                tempPath.lineTo(mx + 8f, my - 10f)
                tempPath.lineTo(mx, my - 2f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)

                // Cute `:3` kitty mouth
                strokePaint.color = 0xFF26211E.toInt()
                strokePaint.strokeWidth = 3.5f
                if (sleeping) {
                    canvas.drawCircle(mx, my + 8f, 6f, strokePaint)
                } else {
                    tempRect.set(mx - 15f, my - 6f, mx, my + 10f)
                    canvas.drawArc(tempRect, 15f, 155f, false, strokePaint)
                    tempRect.set(mx, my - 6f, mx + 15f, my + 10f)
                    canvas.drawArc(tempRect, 10f, 155f, false, strokePaint)
                    if (mood == "happy" || mood == "love") {
                        fillPaint.color = 0xFFE04F5F.toInt()
                        tempRect.set(mx - 9f, my + 5f, mx + 9f, my + 19f)
                        canvas.drawOval(tempRect, fillPaint)
                    }
                }
                return
            }

            "fox", "bear", "panda", "bunny" -> {
                fillPaint.color = if (pet == "bunny") 0xFFFF8FA3.toInt() else 0xFF26211E.toInt()
                val nw = if (pet == "bear") 13f else 9.5f
                val nh = if (pet == "bear") 8.5f else 6.5f
                tempRect.set(mx - nw, my - 6f - nh, mx + nw, my - 6f + nh)
                canvas.drawOval(tempRect, fillPaint)
            }
        }

        strokePaint.color = 0xFF26211E.toInt()
        strokePaint.strokeWidth = 3.6f

        when {
            sleeping -> {
                canvas.drawCircle(mx, my + 6f, 7f, strokePaint)
            }
            mood == "surprised" -> {
                fillPaint.color = 0xFFD64550.toInt()
                tempRect.set(mx - 9f, my - 4f, mx + 9f, my + 20f)
                canvas.drawOval(tempRect, fillPaint)
            }
            mood == "happy" || mood == "love" -> {
                fillPaint.color = 0xFFE04F5F.toInt()
                tempRect.set(mx - 17f, my - 13f, mx + 17f, my + 19f)
                canvas.drawArc(tempRect, 9f, 162f, true, fillPaint)
                if (pet == "bunny") {
                    fillPaint.color = Color.WHITE
                    canvas.drawRect(mx - 7f, my + 1f, mx - 1f, my + 10f, fillPaint)
                    canvas.drawRect(mx + 1f, my + 1f, mx + 7f, my + 10f, fillPaint)
                }
            }
            else -> {
                val mw = if (pet == "frog") 28f else 14f
                tempRect.set(mx - mw, my - 10f, mx + mw, my + 16f)
                canvas.drawArc(tempRect, 22f, 136f, false, strokePaint)
                if (pet == "frog") {
                    // Cute tiny nostrils
                    fillPaint.color = 0xFF1E5E24.toInt()
                    canvas.drawCircle(mx - 8f, my - 20f, 2.5f, fillPaint)
                    canvas.drawCircle(mx + 8f, my - 20f, 2.5f, fillPaint)
                }
                if (mood == "silly" || vibe == "funny") {
                    fillPaint.color = 0xFFFF6B8B.toInt()
                    tempRect.set(mx - 3f, my + 7f, mx + 11f, my + 20f)
                    canvas.drawArc(tempRect, 0f, 180f, true, fillPaint)
                }
            }
        }
    }

    private fun drawFrontDetails(canvas: Canvas, pet: String, pal: PetPalette, lx: Float, ly: Float) {
        when (pet) {
            "dog" -> {
                // Red puppy collar + shiny golden tag
                strokePaint.color = 0xFFEF4444.toInt()
                strokePaint.strokeWidth = 10f
                tempRect.set(-64f, 66f, 64f, 102f)
                canvas.drawArc(tempRect, 24f, 132f, false, strokePaint)
                fillPaint.color = 0xFFFFD43B.toInt()
                canvas.drawCircle(0f, 94f, 9f, fillPaint)
                strokePaint.color = 0xFFD99100.toInt()
                strokePaint.strokeWidth = 2f
                canvas.drawCircle(0f, 94f, 9f, strokePaint)
                // Tiny puppy paws
                fillPaint.color = pal.belly
                for (side in intArrayOf(-1, 1)) {
                    tempRect.set(side * 42f - 15f, 84f, side * 42f + 15f, 104f)
                    canvas.drawOval(tempRect, fillPaint)
                }
            }
            "cat" -> {
                // Dainty little front kitty paws
                fillPaint.color = pal.belly
                for (side in intArrayOf(-1, 1)) {
                    tempRect.set(side * 34f - 13f, 84f, side * 34f + 13f, 101f)
                    canvas.drawOval(tempRect, fillPaint)
                }
            }
            "bird", "penguin" -> {
                // Perched orange 3-toe feet
                fillPaint.color = 0xFFFF9F1C.toInt()
                for (side in intArrayOf(-1, 1)) {
                    tempRect.set(side * 26f - 13f, 90f, side * 26f + 13f, 105f)
                    canvas.drawOval(tempRect, fillPaint)
                }
            }
            "frog" -> {
                fillPaint.color = pal.dark
                for (side in intArrayOf(-1, 1)) {
                    tempRect.set(side * 44f - 18f, 84f, side * 44f + 18f, 100f)
                    canvas.drawOval(tempRect, fillPaint)
                }
            }
        }
    }

    private fun drawAccessory(canvas: Canvas, acc: String, lx: Float, ly: Float, t: Float) {
        if (acc == "none") return
        canvas.save()
        when (acc) {
            "sunglasses" -> {
                val y = -8f + ly
                fillPaint.color = 0xFF141824.toInt()
                strokePaint.color = 0xFF38BDF8.toInt()
                strokePaint.strokeWidth = 3f
                for (side in intArrayOf(-1, 1)) {
                    val left = side * 33f + lx - 22f
                    tempRect.set(left, y - 14f, left + 44f, y + 14f)
                    canvas.drawRoundRect(tempRect, 9f, 9f, fillPaint)
                    canvas.drawRoundRect(tempRect, 9f, 9f, strokePaint)
                }
                canvas.drawLine(-11f + lx, y - 4f, 11f + lx, y - 4f, strokePaint)
            }
            "crown" -> {
                canvas.translate(lx * 0.5f, -94f)
                fillPaint.color = 0xFFFFD43B.toInt()
                strokePaint.color = 0xFFD99100.toInt()
                strokePaint.strokeWidth = 3f
                tempPath.reset()
                tempPath.moveTo(-28f, 0f)
                tempPath.lineTo(-32f, -28f)
                tempPath.lineTo(-12f, -14f)
                tempPath.lineTo(0f, -34f)
                tempPath.lineTo(12f, -14f)
                tempPath.lineTo(32f, -28f)
                tempPath.lineTo(28f, 0f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                canvas.drawPath(tempPath, strokePaint)
            }
            "ribbon" -> {
                canvas.translate(46f + lx * 0.5f, -76f)
                canvas.rotate(20f)
                fillPaint.color = 0xFFFF4D79.toInt()
                tempPath.reset()
                tempPath.moveTo(0f, 0f)
                tempPath.lineTo(-20f, -13f)
                tempPath.lineTo(-20f, 13f)
                tempPath.close()
                tempPath.moveTo(0f, 0f)
                tempPath.lineTo(20f, -13f)
                tempPath.lineTo(20f, 13f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                canvas.drawCircle(0f, 0f, 6f, fillPaint)
            }
            "flower" -> {
                canvas.translate(52f + lx * 0.5f, -74f)
                fillPaint.color = 0xFFFF8FA3.toInt()
                for (i in 0 until 5) {
                    val a = (i * 2f * PI.toFloat()) / 5f
                    canvas.drawCircle(cos(a) * 11f, sin(a) * 11f, 8f, fillPaint)
                }
                fillPaint.color = 0xFFFFD43B.toInt()
                canvas.drawCircle(0f, 0f, 7f, fillPaint)
            }
            "cap" -> {
                canvas.translate(lx * 0.4f, -82f)
                fillPaint.color = 0xFF3B82F6.toInt()
                tempRect.set(-52f, -52f, 52f, 52f)
                canvas.drawArc(tempRect, 180f, 180f, true, fillPaint)
                fillPaint.color = 0xFF1D4ED8.toInt()
                canvas.save()
                canvas.translate(22f, 0f)
                canvas.rotate(5f)
                tempRect.set(-48f, -10f, 48f, 10f)
                canvas.drawOval(tempRect, fillPaint)
                canvas.restore()
            }
            "headphones" -> {
                strokePaint.color = 0xFF334155.toInt()
                strokePaint.strokeWidth = 7f
                tempRect.set(-103f, -108f, 103f, 98f)
                canvas.drawArc(tempRect, 194f, 152f, false, strokePaint)
                fillPaint.color = 0xFFEF4444.toInt()
                for (side in intArrayOf(-1, 1)) {
                    val left = side * 96f - 11f
                    tempRect.set(left, -22f, left + 22f, 20f)
                    canvas.drawRoundRect(tempRect, 10f, 10f, fillPaint)
                }
            }
            "nightcap" -> {
                canvas.translate(lx * 0.4f, -84f)
                fillPaint.color = 0xFF6366F1.toInt()
                tempPath.reset()
                tempPath.moveTo(-48f, 4f)
                tempPath.quadTo(0f, -72f, 65f, -15f)
                tempPath.quadTo(15f, -12f, 48f, 4f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(66f, -14f, 11f, fillPaint)
            }
            "chai" -> {
                val cx = 76f
                val cy = 44f + sin(t * 3f) * 4f
                fillPaint.color = 0xFFF8FAFC.toInt()
                tempRect.set(cx - 16f, cy - 16f, cx + 16f, cy + 16f)
                canvas.drawRoundRect(tempRect, 7f, 7f, fillPaint)
                fillPaint.color = 0xFFB45309.toInt()
                canvas.drawRect(cx - 13f, cy - 12f, cx + 13f, cy - 4f, fillPaint)
                strokePaint.color = 0xAAFFFFFF.toInt()
                strokePaint.strokeWidth = 2.2f
                val steamY = sin(t * 4f) * 3f
                canvas.drawLine(cx - 5f, cy - 22f, cx - 3f, cy - 34f + steamY, strokePaint)
                canvas.drawLine(cx + 5f, cy - 20f, cx + 7f, cy - 32f - steamY, strokePaint)
            }
        }
        canvas.restore()
    }

    private fun drawHeart(canvas: Canvas, x: Float, y: Float, size: Float, color: Int) {
        canvas.save()
        canvas.translate(x, y)
        fillPaint.color = color
        tempPath.reset()
        tempPath.moveTo(0f, size * 0.35f)
        tempPath.cubicTo(-size, -size * 0.35f, -size * 0.5f, -size * 1.05f, 0f, -size * 0.45f)
        tempPath.cubicTo(size * 0.5f, -size * 1.05f, size, -size * 0.35f, 0f, size * 0.35f)
        tempPath.close()
        canvas.drawPath(tempPath, fillPaint)
        canvas.restore()
    }

    private fun drawSparkle(canvas: Canvas, x: Float, y: Float, size: Float, rotDeg: Float, color: Int) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotDeg)
        fillPaint.color = color
        tempPath.reset()
        val inner = size * 0.28f
        tempPath.moveTo(0f, -size)
        tempPath.lineTo(inner, -inner)
        tempPath.lineTo(size, 0f)
        tempPath.lineTo(inner, inner)
        tempPath.lineTo(0f, size)
        tempPath.lineTo(-inner, inner)
        tempPath.lineTo(-size, 0f)
        tempPath.lineTo(-inner, -inner)
        tempPath.close()
        canvas.drawPath(tempPath, fillPaint)
        canvas.restore()
    }

    private fun drawParticles(canvas: Canvas, dt: Float) {
        for (p in particlePool) {
            if (!p.active) continue
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += (when (p.kind) { KIND_ZZZ -> -18f; KIND_TRAIL -> -8f; KIND_EMOJI -> 125f; else -> 180f }) * dt
            p.rot += p.rotSpeed * dt
            p.life -= p.decay * dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            val a = (p.life.coerceIn(0f, 1f) * 255f).toInt()
            val col = Color.argb(a, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
            when (p.kind) {
                KIND_HEART -> drawHeart(canvas, p.x, p.y, p.size * (0.75f + p.life * 0.35f), col)
                KIND_SPARKLE -> drawSparkle(canvas, p.x, p.y, p.size * (0.65f + p.life * 0.5f), p.rot, col)
                KIND_ZZZ -> {
                    textPaint.color = col
                    textPaint.textSize = p.size
                    canvas.drawText("Z", p.x, p.y, textPaint)
                }
                KIND_EMOJI -> {
                    textPaint.color = Color.argb(a, 255, 255, 255)
                    textPaint.textSize = p.size * (0.85f + p.life * 0.25f)
                    canvas.drawText(p.emoji, p.x, p.y, textPaint)
                }
                KIND_TRAIL -> {
                    val softCol = Color.argb((a * 0.42f).toInt(), Color.red(p.color), Color.green(p.color), Color.blue(p.color))
                    fillPaint.color = softCol
                    canvas.drawCircle(p.x, p.y, p.size * 1.45f * p.life, fillPaint)
                    fillPaint.color = col
                    canvas.drawCircle(p.x, p.y, p.size * 0.65f * p.life, fillPaint)
                }
                else -> {
                    fillPaint.color = col
                    canvas.drawCircle(p.x, p.y, p.size * p.life, fillPaint)
                }
            }
        }
    }
}
