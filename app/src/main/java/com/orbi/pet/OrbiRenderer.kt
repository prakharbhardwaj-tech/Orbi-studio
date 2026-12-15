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
        val speed: Float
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

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var life: Float,
        val decay: Float,
        val size: Float,
        val symbol: String
    )

    private val petNatural = mapOf(
        "orbi" to PetPalette(0xFFFFCE3A.toInt(), 0xFFFFF2A6.toInt(), 0xFFE59400.toInt(), 0xFFFFF6C7.toInt(), 0xFFFF7B89.toInt()),
        "dog" to PetPalette(0xFFC98A53.toInt(), 0xFFEBC094.toInt(), 0xFF8A5226.toInt(), 0xFFF7DFC2.toInt(), 0xFFFF858D.toInt()),
        "cat" to PetPalette(0xFFF4A261.toInt(), 0xFFFFD3A8.toInt(), 0xFFC46D29.toInt(), 0xFFFFF0DF.toInt(), 0xFFFF8296.toInt()),
        "bird" to PetPalette(0xFFFFD43B.toInt(), 0xFFFFF3A8.toInt(), 0xFFE09F00.toInt(), 0xFFFFF8CC.toInt(), 0xFFFF758F.toInt()),
        "bunny" to PetPalette(0xFFF5EFEA.toInt(), 0xFFFFFFFF.toInt(), 0xFFCFC4BC.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF8FA3.toInt()),
        "panda" to PetPalette(0xFFF7F9FC.toInt(), 0xFFFFFFFF.toInt(), 0xFFCBD2DF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF8FA3.toInt()),
        "fox" to PetPalette(0xFFF26B21.toInt(), 0xFFFFA56E.toInt(), 0xFFB54007.toInt(), 0xFFFFF5EB.toInt(), 0xFFFF758F.toInt()),
        "bear" to PetPalette(0xFF9C623B.toInt(), 0xFFC98E63.toInt(), 0xFF66381A.toInt(), 0xFFE6B894.toInt(), 0xFFFF7B89.toInt()),
        "frog" to PetPalette(0xFF57CC5B.toInt(), 0xFF9EF09E.toInt(), 0xFF2B8A32.toInt(), 0xFFD8F8D4.toInt(), 0xFFFF85A1.toInt()),
        "penguin" to PetPalette(0xFF2C364D.toInt(), 0xFF566585.toInt(), 0xFF161C29.toInt(), 0xFFF8FAFC.toInt(), 0xFFFF8598.toInt()),
        "owl" to PetPalette(0xFF8D6E63.toInt(), 0xFFBCAAA4.toInt(), 0xFF5D4037.toInt(), 0xFFEFEBE9.toInt(), 0xFFFF8A80.toInt()),
        "alien" to PetPalette(0xFF5CE6A0.toInt(), 0xFFA8FFD2.toInt(), 0xFF1FA364.toInt(), 0xFFD6FFEA.toInt(), 0xFFFF7EB3.toInt())
    )

    private val skinPalettes = mapOf(
        "gold" to PetPalette(0xFFFFD23F.toInt(), 0xFFFFF3A8.toInt(), 0xFFD99100.toInt(), 0xFFFFF7CC.toInt(), 0xFFFF7B89.toInt()),
        "peach" to PetPalette(0xFFFF9E7D.toInt(), 0xFFFFD2C2.toInt(), 0xFFD96443.toInt(), 0xFFFFEAE3.toInt(), 0xFFFF5C77.toInt()),
        "mint" to PetPalette(0xFF5CE1A6.toInt(), 0xFFB0F7D6.toInt(), 0xFF239E68.toInt(), 0xFFDCFCEB.toInt(), 0xFFFF7B9C.toInt()),
        "cyan" to PetPalette(0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF0284C7.toInt(), 0xFFE0F2FE.toInt(), 0xFFFF7B9C.toInt()),
        "lavender" to PetPalette(0xFFB794F4.toInt(), 0xFFE9D8FD.toInt(), 0xFF7C4DFF.toInt(), 0xFFF3E8FF.toInt(), 0xFFFF7EB6.toInt()),
        "rose" to PetPalette(0xFFFB7185.toInt(), 0xFFFECDD3.toInt(), 0xFFBE123C.toInt(), 0xFFFFE4E6.toInt(), 0xFFFF4769.toInt()),
        "midnight" to PetPalette(0xFFF59E0B.toInt(), 0xFFFDE68A.toInt(), 0xFFB45309.toInt(), 0xFFFEF3C7.toInt(), 0xFFFF758F.toInt())
    )

    // Config state
    private var petType = "orbi"
    private var gender = "neutral"
    private var vibe = "cute"
    private var skin = "natural"
    private var accessory = "auto"
    private var skyMode = "auto"
    private var sizeScale = 1.0f
    private var posY = 0.54f
    private var sleepHour = 23
    private var wakeHour = 6
    private var energy = "normal"
    private var showSkyline = true
    private var sfxEnabled = true
    private var sfxVolume = 0.75f
    private var musicMode = "off"
    private var musicVolume = 0.45f

    // Physics & animation state
    private var widthPx = 0f
    private var heightPx = 0f
    private var orbiX = 0f
    private var orbiY = 0f
    private var orbiVy = 0f
    private var orbiR = 90f
    private var squashX = 1f
    private var squashY = 1f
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
    private var wakeOverrideTimer = 0f
    private var pettingEnergy = 0f

    private var lastFrameNanos = 0L
    private var isVisible = true
    private var isPointerDown = false
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var lastTapMs = 0L

    private val rng = Random(SystemClock.elapsedRealtime())
    private val stars = Array(55) {
        Star(
            x = rng.nextFloat(),
            y = rng.nextFloat() * 0.72f,
            r = 1.2f + rng.nextFloat() * 2.2f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            speed = 1.2f + rng.nextFloat() * 2.2f
        )
    }

    private val clouds = Array(5) { i ->
        Cloud(
            x = (i / 5f) + rng.nextFloat() * 0.15f,
            y = 0.10f + (i % 3) * 0.08f,
            scale = 0.75f + rng.nextFloat() * 0.55f,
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

    private val particles = ArrayList<Particle>(40)

    // Reusable Paints & Paths (zero per-frame allocations for 120Hz/165Hz smoothness)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val tempPath = Path()
    private val tempRect = RectF()

    // Cached sky gradient
    private var cachedSkyKey = ""
    private var cachedSkyH = -1f
    private var cachedSkyShader: LinearGradient? = null

    fun applyConfigJson(rawJson: String) {
        try {
            val obj = JSONObject(rawJson)
            petType = obj.optString("petType", "orbi")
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
            sfxEnabled = obj.optBoolean("sfxEnabled", true)
            sfxVolume = obj.optDouble("sfxVolume", 0.75).toFloat()
            musicMode = obj.optString("musicMode", "off")
            musicVolume = obj.optDouble("musicVolume", 0.45).toFloat()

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
        val firstInit = (widthPx <= 0f || heightPx <= 0f)
        widthPx = w
        heightPx = h
        if (firstInit) {
            orbiX = w * 0.5f
            orbiY = h * posY
        }
    }

    fun triggerDemoTrick() {
        spinTimer = 0.65f
        orbiVy = -340f
        val moods = arrayOf("happy", "love", "wink", "silly")
        setMood(moods[rng.nextInt(moods.size)], 2.5f)
        spawnBurst(orbiX, orbiY, "✨", 7)
        audioEngine.playSfx("spin", sfxEnabled, sfxVolume)
    }

    fun onPointerDown(x: Float, y: Float) {
        isPointerDown = true
        lastPointerX = x
        lastPointerY = y
        lookAtPoint(x, y, 2.0f)

        if (isSleepSchedule() && wakeOverrideTimer <= 0f) {
            wakeOverrideTimer = 18f
            setMood("surprised", 1.8f)
            orbiVy = -220f
            squashX = 1.16f
            squashY = 0.84f
            spawnBurst(orbiX, orbiY - orbiR * 0.5f, "💤", 4)
            audioEngine.playSfx("boing", sfxEnabled, sfxVolume)
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs < 320L) {
            spinTimer = 0.65f
            orbiVy = -380f
            squashX = 0.84f
            squashY = 1.18f
            setMood("happy", 2.6f)
            spawnBurst(orbiX, orbiY, "✨", 8)
            audioEngine.playSfx("spin", sfxEnabled, sfxVolume)
        } else {
            val moods = arrayOf("happy", "love", "surprised", "wink", "silly")
            val pick = moods[rng.nextInt(moods.size)]
            setMood(pick, 2.2f)
            orbiVy = -240f * getEnergyMultiplier()
            squashX = 1.18f
            squashY = 0.82f
            spawnBurst(x, y, if (pick == "love") "❤️" else "⭐", 5)
            audioEngine.playSfx(if (pick == "love") "love" else "boing", sfxEnabled, sfxVolume)
        }
        lastTapMs = now
    }

    fun onPointerMove(x: Float, y: Float) {
        lookAtPoint(x, y, 1.4f)
        if (!isPointerDown) return
        val dist = hypot(x - lastPointerX, y - lastPointerY)
        if (dist > 10f) {
            pettingEnergy += dist * 0.015f
            if (pettingEnergy > 1.2f) {
                pettingEnergy = 0f
                setMood("love", 2.0f)
                spawnBurst(x, y - 15f, "❤️", 3)
                audioEngine.playSfx("love", sfxEnabled, sfxVolume)
            }
        }
        lastPointerX = x
        lastPointerY = y
    }

    fun onPointerUp() {
        isPointerDown = false
    }

    private fun getPalette(): PetPalette {
        if (skin != "natural") {
            skinPalettes[skin]?.let { return it }
        }
        return petNatural[petType] ?: petNatural.getValue("orbi")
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

    private fun isCurrentlySleeping(): Boolean = isSleepSchedule() && wakeOverrideTimer <= 0f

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

    private fun spawnBurst(x: Float, y: Float, symbol: String, count: Int) {
        if (particles.size > 36) {
            particles.subList(0, particles.size - 24).clear()
        }
        for (i in 0 until count) {
            val ang = (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 2.4f
            val spd = 70f + rng.nextFloat() * 130f
            particles.add(
                Particle(
                    x = x + (rng.nextFloat() - 0.5f) * 30f,
                    y = y + (rng.nextFloat() - 0.5f) * 20f,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - 30f,
                    life = 1.0f,
                    decay = 0.85f + rng.nextFloat() * 0.45f,
                    size = 24f + rng.nextFloat() * 14f,
                    symbol = symbol
                )
            )
        }
    }

    fun renderFrame(canvas: Canvas, frameTimeNanos: Long) {
        val W = if (widthPx > 0f) widthPx else canvas.width.toFloat()
        val H = if (heightPx > 0f) heightPx else canvas.height.toFloat()
        if (W <= 0f || H <= 0f) return

        if (lastFrameNanos == 0L) lastFrameNanos = frameTimeNanos
        val rawDt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = frameTimeNanos
        val dt = rawDt.coerceIn(0.002f, 0.05f)
        val t = (frameTimeNanos / 1_000_000_000.0).toFloat()

        if (wakeOverrideTimer > 0f) {
            wakeOverrideTimer = max(0f, wakeOverrideTimer - dt)
        }
        val sleeping = isCurrentlySleeping()

        val baseSpan = if (W > H) min(W * 0.34f, H * 0.44f) else min(W, H) * 0.50f
        val targetR = baseSpan * (if (sleeping) 0.40f else 0.50f) * sizeScale
        orbiR = damp(orbiR, targetR, 6f, dt)

        val homeX = W * 0.5f
        val homeY = H * posY
        val floatFreq = if (sleeping) 1.4f else 2.3f * getEnergyMultiplier()
        val floatAmp = if (sleeping) 4f else 9f
        val floatOffset = sin(t * floatFreq) * floatAmp

        orbiVy += 980f * dt
        orbiY += orbiVy * dt
        if (orbiY >= homeY + floatOffset) {
            if (orbiVy > 110f) {
                squashX = 1.14f
                squashY = 0.86f
            }
            orbiY = homeY + floatOffset
            orbiVy = 0f
        }
        orbiX = damp(orbiX, homeX, 8f, dt)
        squashX = damp(squashX, 1f, 10f, dt)
        squashY = damp(squashY, 1f, 10f, dt)

        if (spinTimer > 0f) {
            spinTimer = max(0f, spinTimer - dt)
        }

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
        lookX = damp(lookX, targetLookX, 7f, dt)
        lookY = damp(lookY, targetLookY, 7f, dt)

        blinkTimer -= dt
        if (blinkTimer <= 0f) {
            if (!isBlinking) {
                isBlinking = true
                blinkTimer = 0.13f
            } else {
                isBlinking = false
                blinkTimer = 2.2f + rng.nextFloat() * 3.2f
            }
        }

        actionTimer -= dt * getEnergyMultiplier()
        if (actionTimer <= 0f) {
            actionTimer = 3.2f + rng.nextFloat() * 3.5f
            if (sleeping) {
                spawnBurst(orbiX + orbiR * 0.4f, orbiY - orbiR * 0.6f, "💤", 1)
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
                        setMood(autoMoods[rng.nextInt(autoMoods.size)], 1.8f)
                    }
                    else -> {
                        orbiVy = -190f
                        squashX = 0.90f
                        squashY = 1.12f
                    }
                }
            }
        }

        val skyKey = resolveSkyKey()
        drawSky(canvas, W, H, t, skyKey)
        drawPet(canvas, H, t, sleeping)
        drawParticles(canvas, dt)
    }

    private fun drawSky(canvas: Canvas, W: Float, H: Float, t: Float, skyKey: String) {
        if (cachedSkyShader == null || cachedSkyKey != skyKey || cachedSkyH != H) {
            val cols = when (skyKey) {
                "sunrise" -> intArrayOf(0xFFFF7E5F.toInt(), 0xFFFEB47B.toInt(), 0xFFFFE29F.toInt())
                "sunset" -> intArrayOf(0xFF2C1654.toInt(), 0xFFB83B5E.toInt(), 0xFFF08A5D.toInt())
                "night" -> intArrayOf(0xFF060918.toInt(), 0xFF0F1B3D.toInt(), 0xFF1B2E59.toInt())
                "aurora" -> intArrayOf(0xFF050B14.toInt(), 0xFF0B2E3B.toInt(), 0xFF14535E.toInt())
                "pastel" -> intArrayOf(0xFFF8BBD0.toInt(), 0xFFE1BEE7.toInt(), 0xFFBBDEFB.toInt())
                else -> intArrayOf(0xFF1E90FF.toInt(), 0xFF56CCF2.toInt(), 0xFFB2EBF2.toInt())
            }
            cachedSkyShader = LinearGradient(
                0f, 0f, 0f, H,
                cols,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            cachedSkyKey = skyKey
            cachedSkyH = H
        }

        fillPaint.shader = cachedSkyShader
        fillPaint.alpha = 255
        canvas.drawRect(0f, 0f, W, H, fillPaint)
        fillPaint.shader = null

        if (skyKey == "aurora") {
            for (i in 0..2) {
                fillPaint.color = if (i % 2 == 0) 0x332ED573 else 0x307B61FF
                tempPath.reset()
                tempPath.moveTo(0f, H * (0.18f + i * 0.06f))
                tempPath.cubicTo(
                    W * 0.35f, H * (0.08f + sin(t * 0.6f + i) * 0.06f),
                    W * 0.65f, H * (0.28f + cos(t * 0.5f + i) * 0.06f),
                    W, H * (0.16f + i * 0.05f)
                )
                tempPath.lineTo(W, H * 0.45f)
                tempPath.lineTo(0f, H * 0.45f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
        }

        if (skyKey == "night" || skyKey == "aurora") {
            fillPaint.color = Color.WHITE
            for (s in stars) {
                val alpha = (0.35f + 0.65f * (0.5f + 0.5f * sin(t * s.speed + s.phase)))
                fillPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
                canvas.drawCircle(s.x * W, s.y * H, s.r, fillPaint)
            }
            fillPaint.alpha = 255

            val cycle = (t * 0.13f) % 1f
            if (cycle < 0.14f) {
                val sp = cycle / 0.14f
                val sx = W * (0.86f - sp * 0.58f)
                val sy = H * (0.09f + sp * 0.20f)
                strokePaint.shader = LinearGradient(
                    sx, sy, sx + 75f, sy - 28f,
                    0xE6FFFFFF.toInt(), 0x00FFFFFF,
                    Shader.TileMode.CLAMP
                )
                strokePaint.strokeWidth = 3f
                canvas.drawLine(sx, sy, sx + 75f, sy - 28f, strokePaint)
                strokePaint.shader = null
            }

            val mx = W * 0.80f
            val my = H * 0.16f
            val moonR = min(W, H) * 0.055f
            fillPaint.shader = RadialGradient(
                mx, my, moonR * 2.2f,
                0x6BFFF9D6, 0x00FFF9D6,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(mx, my, moonR * 2.2f, fillPaint)
            fillPaint.shader = null

            fillPaint.color = 0xFFFFF9D6.toInt()
            canvas.drawCircle(mx, my, moonR, fillPaint)
        } else {
            val sunX = W * 0.80f
            val sunY = if (skyKey == "sunrise" || skyKey == "sunset") H * 0.24f else H * 0.15f
            val sunR = min(W, H) * 0.065f
            fillPaint.shader = RadialGradient(
                sunX, sunY, sunR * 2.3f,
                0x80FFEC99.toInt(), 0x00FFEC99,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(sunX, sunY, sunR * 2.3f, fillPaint)
            fillPaint.shader = null

            fillPaint.color = if (skyKey == "pastel") 0xE0FFF5D2.toInt() else 0xF0FFEC99.toInt()
            canvas.drawCircle(sunX, sunY, sunR, fillPaint)

            fillPaint.color = 0x57FFFFFF
            for (c in clouds) {
                val cx = (((c.x + t * c.speed) % 1.3f) - 0.15f) * W
                val cy = c.y * H
                val r = min(W, H) * 0.055f * c.scale
                canvas.drawCircle(cx, cy, r, fillPaint)
                canvas.drawCircle(cx + r * 0.9f, cy - r * 0.2f, r * 0.85f, fillPaint)
                canvas.drawCircle(cx + r * 1.75f, cy + r * 0.05f, r * 0.72f, fillPaint)
                canvas.drawCircle(cx - r * 0.75f, cy + r * 0.1f, r * 0.68f, fillPaint)
            }
        }

        if (showSkyline) {
            val isDark = skyKey == "night" || skyKey == "aurora" || skyKey == "sunset"
            val bldgColor = if (isDark) 0xE00B1226.toInt() else 0x6118345C
            val baseH = H * 0.11f
            val bw = W / skylineBlocks.size.toFloat()

            for (idx in skylineBlocks.indices) {
                val b = skylineBlocks[idx]
                val x = idx * bw
                val h = baseH * (0.65f + b.h * 4.2f)
                fillPaint.color = bldgColor
                canvas.drawRect(x - 1f, H - h, x + bw + 1f, H, fillPaint)

                if (isDark) {
                    fillPaint.color = 0x6BFFE082
                    for (wi in b.win.indices) {
                        if (b.win[wi] == 1) {
                            val wx = x + bw * 0.28f + (wi % 2) * (bw * 0.32f)
                            val wy = H - h + 16f + (wi / 2) * 18f
                            if (wy < H - 10f) {
                                canvas.drawRect(wx, wy, wx + 6f, wy + 9f, fillPaint)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun drawPet(canvas: Canvas, H: Float, t: Float, sleeping: Boolean) {
        val pal = getPalette()
        val cx = orbiX
        val cy = orbiY
        val r = orbiR
        val lx = lookX * r * 0.16f
        val ly = lookY * r * 0.13f

        // Soft ground shadow
        val shadowY = cy + r * 1.26f
        val jumpLift = max(0f, (H * posY) - cy)
        val shadowW = max(16f, r * (0.76f - min(0.28f, jumpLift * 0.0025f)))
        val shadowH = shadowW * 0.24f
        fillPaint.shader = RadialGradient(
            cx, shadowY, shadowW,
            0x48000000, 0x00000000,
            Shader.TileMode.CLAMP
        )
        tempRect.set(cx - shadowW, shadowY - shadowH, cx + shadowW, shadowY + shadowH)
        canvas.drawOval(tempRect, fillPaint)
        fillPaint.shader = null

        canvas.save()
        canvas.translate(cx, cy)

        if (spinTimer > 0f) {
            val p = 1f - (spinTimer / 0.65f)
            canvas.rotate(p * 360f)
        } else {
            canvas.rotate(lookX * 4.5f)
        }
        canvas.scale(squashX, squashY)

        drawBackFeatures(canvas, petType, pal, r, t)

        // Main 3D shaded orb body
        fillPaint.shader = RadialGradient(
            -r * 0.30f, -r * 0.34f, r * 1.35f,
            intArrayOf(pal.light, pal.main, pal.dark),
            floatArrayOf(0.08f, 0.58f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, r, fillPaint)
        fillPaint.shader = null

        // Rim highlight
        strokePaint.color = 0x3DFFFFFF
        strokePaint.strokeWidth = max(2f, r * 0.025f)
        tempRect.set(-r * 0.985f, -r * 0.985f, r * 0.985f, r * 0.985f)
        canvas.drawArc(tempRect, -153f, 126f, false, strokePaint)

        drawFaceMarkings(canvas, petType, pal, r, lx, ly)

        // Rosy cheeks
        fillPaint.color = pal.cheek
        fillPaint.alpha = if (mood == "love" || gender == "female") 148 else 88
        tempRect.set(-r * 0.59f + lx, r * 0.07f + ly, -r * 0.29f + lx, r * 0.25f + ly)
        canvas.drawOval(tempRect, fillPaint)
        tempRect.set(r * 0.29f + lx, r * 0.07f + ly, r * 0.59f + lx, r * 0.25f + ly)
        canvas.drawOval(tempRect, fillPaint)
        fillPaint.alpha = 255

        drawEyesAndBrows(canvas, petType, pal, r, lx, ly, sleeping)
        drawMouthAndSnout(canvas, petType, r, lx, ly, sleeping)

        val activeAcc = resolveAccessory(sleeping)
        drawAccessory(canvas, activeAcc, r, lx, ly, t)

        canvas.restore()
    }

    private fun drawBackFeatures(canvas: Canvas, pet: String, pal: PetPalette, r: Float, t: Float) {
        val wiggleDeg = sin(t * 3.5f) * 3.5f
        when (pet) {
            "cat", "fox" -> {
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * r * 0.56f, -r * 0.68f)
                    canvas.rotate(side * 16f + wiggleDeg)
                    fillPaint.color = pal.dark
                    tempPath.reset()
                    tempPath.moveTo(-r * 0.26f, r * 0.25f)
                    tempPath.lineTo(0f, -r * 0.42f)
                    tempPath.lineTo(r * 0.26f, r * 0.25f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)

                    fillPaint.color = if (pet == "fox") 0xFFFFF5EB.toInt() else 0xFFFF9EB5.toInt()
                    tempPath.reset()
                    tempPath.moveTo(-r * 0.14f, r * 0.16f)
                    tempPath.lineTo(0f, -r * 0.24f)
                    tempPath.lineTo(r * 0.14f, r * 0.16f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    canvas.restore()
                }
            }
            "bunny" -> {
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * r * 0.34f, -r * 0.85f)
                    canvas.rotate(side * 7f + wiggleDeg)
                    fillPaint.color = pal.main
                    tempRect.set(-r * 0.17f, -r * 0.84f, r * 0.17f, r * 0.12f)
                    canvas.drawOval(tempRect, fillPaint)
                    fillPaint.color = 0xFFFFACC7.toInt()
                    tempRect.set(-r * 0.09f, -r * 0.69f, r * 0.09f, -r * 0.01f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "bear", "panda" -> {
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = if (pet == "panda") 0xFF1E2430.toInt() else pal.dark
                    canvas.drawCircle(side * r * 0.66f, -r * 0.68f, r * 0.28f, fillPaint)
                    if (pet == "bear") {
                        fillPaint.color = pal.belly
                        canvas.drawCircle(side * r * 0.66f, -r * 0.68f, r * 0.15f, fillPaint)
                    }
                }
            }
            "dog" -> {
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * r * 0.82f, -r * 0.22f)
                    canvas.rotate(side * 14f + wiggleDeg)
                    fillPaint.color = pal.dark
                    tempRect.set(-r * 0.22f, -r * 0.20f, r * 0.22f, r * 0.68f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "frog" -> {
                fillPaint.color = pal.main
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawCircle(side * r * 0.42f, -r * 0.84f, r * 0.27f, fillPaint)
                }
            }
            "bird", "penguin" -> {
                fillPaint.color = pal.dark
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * r * 0.94f, r * 0.10f)
                    canvas.rotate(side * (20f + sin(t * 5f) * 7f))
                    tempRect.set(-r * 0.16f, -r * 0.34f, r * 0.16f, r * 0.34f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
                if (pet == "bird") {
                    canvas.save()
                    canvas.translate(0f, -r * 1.02f)
                    canvas.rotate(-12f)
                    tempRect.set(-r * 0.10f, -r * 0.20f, r * 0.10f, r * 0.20f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "owl" -> {
                fillPaint.color = pal.dark
                for (side in intArrayOf(-1, 1)) {
                    tempPath.reset()
                    tempPath.moveTo(side * r * 0.45f, -r * 0.78f)
                    tempPath.lineTo(side * r * 0.72f, -r * 1.04f)
                    tempPath.lineTo(side * r * 0.76f, -r * 0.65f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                }
            }
            "alien" -> {
                for (side in intArrayOf(-1, 1)) {
                    val tipX = side * r * 0.42f + sin(t * 4f + side) * 6f
                    val tipY = -r * 1.24f
                    strokePaint.color = pal.dark
                    strokePaint.strokeWidth = max(4f, r * 0.045f)
                    canvas.drawLine(side * r * 0.26f, -r * 0.88f, tipX, tipY, strokePaint)
                    fillPaint.color = 0xFFFFE066.toInt()
                    canvas.drawCircle(tipX, tipY, r * 0.11f, fillPaint)
                }
            }
        }
    }

    private fun drawFaceMarkings(canvas: Canvas, pet: String, pal: PetPalette, r: Float, lx: Float, ly: Float) {
        when (pet) {
            "panda" -> {
                fillPaint.color = 0xFF1E2430.toInt()
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * r * 0.34f + lx, -r * 0.05f + ly)
                    canvas.rotate(side * -14f)
                    tempRect.set(-r * 0.23f, -r * 0.18f, r * 0.23f, r * 0.18f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "penguin", "owl" -> {
                fillPaint.color = pal.belly
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawCircle(side * r * 0.28f + lx, -r * 0.02f + ly, r * 0.32f, fillPaint)
                }
                tempRect.set(lx - r * 0.46f, ly - r * 0.08f, lx + r * 0.46f, ly + r * 0.64f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "bear", "dog", "fox" -> {
                fillPaint.color = pal.belly
                tempRect.set(lx - r * 0.34f, ly - r * 0.02f, lx + r * 0.34f, ly + r * 0.50f)
                canvas.drawOval(tempRect, fillPaint)
            }
        }
    }

    private fun drawEyesAndBrows(
        canvas: Canvas,
        pet: String,
        pal: PetPalette,
        r: Float,
        lx: Float,
        ly: Float,
        sleeping: Boolean
    ) {
        val eyeSpacing = r * 0.33f
        val eyeY = (if (pet == "frog") -r * 0.78f else -r * 0.06f) + ly
        val eyeR = r * when (vibe) {
            "cute" -> 0.17f
            "mature" -> 0.14f
            else -> 0.16f
        }

        for (side in intArrayOf(-1, 1)) {
            val ex = side * eyeSpacing + lx

            // Eyebrow
            strokePaint.color = 0xFF2A1E17.toInt()
            strokePaint.strokeWidth = max(3f, r * (if (gender == "male") 0.048f else 0.032f))
            val browY = eyeY - eyeR * 1.38f
            if (vibe == "mature") {
                canvas.drawLine(ex - r * 0.12f, browY, ex + r * 0.12f, browY, strokePaint)
            } else {
                tempPath.reset()
                tempPath.moveTo(ex - r * 0.11f, browY + 3f)
                tempPath.quadTo(ex, browY - 5f, ex + r * 0.11f, browY + 3f)
                canvas.drawPath(tempPath, strokePaint)
            }

            if (sleeping || isBlinking) {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = max(3.5f, r * 0.04f)
                val arcR = eyeR * 0.72f
                tempRect.set(ex - arcR, eyeY - arcR, ex + arcR, eyeY + arcR)
                canvas.drawArc(tempRect, 27f, 126f, false, strokePaint)
                continue
            }

            if (mood == "happy" || (mood == "wink" && side == 1)) {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = max(3.5f, r * 0.045f)
                val arcR = eyeR * 0.75f
                val cyArc = eyeY + eyeR * 0.25f
                tempRect.set(ex - arcR, cyArc - arcR, ex + arcR, cyArc + arcR)
                canvas.drawArc(tempRect, 207f, 126f, false, strokePaint)
                continue
            }

            if (mood == "love") {
                drawHeart(canvas, ex, eyeY, eyeR * 0.95f, 0xFFFF3B6B.toInt())
                continue
            }

            // Sclera
            fillPaint.color = Color.WHITE
            canvas.drawCircle(ex, eyeY, eyeR, fillPaint)

            // Pupil
            val pupilShiftX = lookX * eyeR * 0.32f + (if (vibe == "funny") side * 3f else 0f)
            val pupilShiftY = lookY * eyeR * 0.32f
            fillPaint.color = 0xFF181A20.toInt()
            canvas.drawCircle(ex + pupilShiftX, eyeY + pupilShiftY, eyeR * 0.64f, fillPaint)

            // Catchlights
            fillPaint.color = Color.WHITE
            canvas.drawCircle(ex + pupilShiftX - eyeR * 0.22f, eyeY + pupilShiftY - eyeR * 0.24f, eyeR * 0.24f, fillPaint)
            canvas.drawCircle(ex + pupilShiftX + eyeR * 0.20f, eyeY + pupilShiftY + eyeR * 0.18f, eyeR * 0.11f, fillPaint)

            if (vibe == "mature") {
                fillPaint.color = pal.main
                canvas.drawRect(ex - eyeR * 1.05f, eyeY - eyeR * 1.05f, ex + eyeR * 1.05f, eyeY - eyeR * 0.40f, fillPaint)
            }
            if (gender == "female") {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = max(2.5f, r * 0.026f)
                canvas.drawLine(
                    ex + side * eyeR * 0.85f,
                    eyeY - eyeR * 0.35f,
                    ex + side * eyeR * 1.25f,
                    eyeY - eyeR * 0.62f,
                    strokePaint
                )
            }
        }
    }

    private fun drawMouthAndSnout(canvas: Canvas, pet: String, r: Float, lx: Float, ly: Float, sleeping: Boolean) {
        val mx = lx
        val my = r * 0.22f + ly

        if (pet == "bird" || pet == "penguin" || pet == "owl") {
            fillPaint.color = 0xFFFF9F1C.toInt()
            tempPath.reset()
            tempPath.moveTo(mx - r * 0.12f, my - r * 0.05f)
            tempPath.lineTo(mx + r * 0.12f, my - r * 0.05f)
            tempPath.lineTo(mx, my + r * 0.14f)
            tempPath.close()
            canvas.drawPath(tempPath, fillPaint)
            return
        }

        if (pet in listOf("cat", "dog", "bunny", "bear", "fox", "panda")) {
            fillPaint.color = if (pet == "bunny") 0xFFFF8FA3.toInt() else 0xFF26211E.toInt()
            tempRect.set(mx - r * 0.085f, my - r * 0.118f, mx + r * 0.085f, my - r * 0.002f)
            canvas.drawOval(tempRect, fillPaint)
        }

        strokePaint.color = 0xFF26211E.toInt()
        strokePaint.strokeWidth = max(3f, r * 0.036f)

        when {
            sleeping -> {
                canvas.drawCircle(mx, my + r * 0.06f, r * 0.07f, strokePaint)
            }
            mood == "surprised" -> {
                fillPaint.color = 0xFFD64550.toInt()
                tempRect.set(mx - r * 0.09f, my - r * 0.04f, mx + r * 0.09f, my + r * 0.20f)
                canvas.drawOval(tempRect, fillPaint)
            }
            mood == "happy" || mood == "love" -> {
                fillPaint.color = 0xFFE04F5F.toInt()
                val mr = r * 0.16f
                val cyM = my + r * 0.03f
                tempRect.set(mx - mr, cyM - mr, mx + mr, cyM + mr)
                canvas.drawArc(tempRect, 9f, 162f, true, fillPaint)
            }
            else -> {
                val mr = r * 0.13f
                val cyM = my + r * 0.02f
                tempRect.set(mx - mr, cyM - mr, mx + mr, cyM + mr)
                canvas.drawArc(tempRect, 27f, 126f, false, strokePaint)
                if (mood == "silly" || vibe == "funny") {
                    fillPaint.color = 0xFFFF6B8B.toInt()
                    val tr = r * 0.065f
                    val cyT = my + r * 0.13f
                    tempRect.set(mx + r * 0.04f - tr, cyT - tr, mx + r * 0.04f + tr, cyT + tr)
                    canvas.drawArc(tempRect, 0f, 180f, true, fillPaint)
                }
            }
        }
    }

    private fun drawAccessory(canvas: Canvas, acc: String, r: Float, lx: Float, ly: Float, t: Float) {
        if (acc == "none") return
        canvas.save()
        when (acc) {
            "sunglasses" -> {
                val y = -r * 0.06f + ly
                fillPaint.color = 0xFF141824.toInt()
                strokePaint.color = 0xFF38BDF8.toInt()
                strokePaint.strokeWidth = 3f
                for (side in intArrayOf(-1, 1)) {
                    val left = side * r * 0.33f + lx - r * 0.21f
                    tempRect.set(left, y - r * 0.14f, left + r * 0.42f, y + r * 0.14f)
                    canvas.drawRoundRect(tempRect, 10f, 10f, fillPaint)
                    canvas.drawRoundRect(tempRect, 10f, 10f, strokePaint)
                }
                canvas.drawLine(-r * 0.12f + lx, y - r * 0.04f, r * 0.12f + lx, y - r * 0.04f, strokePaint)
            }
            "crown" -> {
                canvas.translate(lx * 0.5f, -r * 0.96f)
                fillPaint.color = 0xFFFFD43B.toInt()
                strokePaint.color = 0xFFD99100.toInt()
                strokePaint.strokeWidth = 3f
                tempPath.reset()
                tempPath.moveTo(-r * 0.28f, 0f)
                tempPath.lineTo(-r * 0.32f, -r * 0.28f)
                tempPath.lineTo(-r * 0.12f, -r * 0.14f)
                tempPath.lineTo(0f, -r * 0.34f)
                tempPath.lineTo(r * 0.12f, -r * 0.14f)
                tempPath.lineTo(r * 0.32f, -r * 0.28f)
                tempPath.lineTo(r * 0.28f, 0f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                canvas.drawPath(tempPath, strokePaint)
            }
            "ribbon" -> {
                canvas.translate(r * 0.46f + lx * 0.5f, -r * 0.76f)
                canvas.rotate(20f)
                fillPaint.color = 0xFFFF4D79.toInt()
                tempPath.reset()
                tempPath.moveTo(0f, 0f)
                tempPath.lineTo(-r * 0.20f, -r * 0.13f)
                tempPath.lineTo(-r * 0.20f, r * 0.13f)
                tempPath.close()
                tempPath.moveTo(0f, 0f)
                tempPath.lineTo(r * 0.20f, -r * 0.13f)
                tempPath.lineTo(r * 0.20f, r * 0.13f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                canvas.drawCircle(0f, 0f, r * 0.06f, fillPaint)
            }
            "flower" -> {
                canvas.translate(r * 0.52f + lx * 0.5f, -r * 0.74f)
                fillPaint.color = 0xFFFF8FA3.toInt()
                for (i in 0 until 5) {
                    val a = (i * 2f * PI.toFloat()) / 5f
                    canvas.drawCircle(cos(a) * r * 0.11f, sin(a) * r * 0.11f, r * 0.08f, fillPaint)
                }
                fillPaint.color = 0xFFFFD43B.toInt()
                canvas.drawCircle(0f, 0f, r * 0.07f, fillPaint)
            }
            "cap" -> {
                canvas.translate(lx * 0.4f, -r * 0.82f)
                fillPaint.color = 0xFF3B82F6.toInt()
                val cr = r * 0.52f
                tempRect.set(-cr, -cr, cr, cr)
                canvas.drawArc(tempRect, 180f, 180f, true, fillPaint)
                fillPaint.color = 0xFF1D4ED8.toInt()
                canvas.save()
                canvas.translate(r * 0.22f, 0f)
                canvas.rotate(5f)
                tempRect.set(-r * 0.48f, -r * 0.10f, r * 0.48f, r * 0.10f)
                canvas.drawOval(tempRect, fillPaint)
                canvas.restore()
            }
            "headphones" -> {
                strokePaint.color = 0xFF334155.toInt()
                strokePaint.strokeWidth = max(6f, r * 0.07f)
                val hr = r * 1.03f
                tempRect.set(-hr, -r * 0.05f - hr, hr, -r * 0.05f + hr)
                canvas.drawArc(tempRect, 194f, 152f, false, strokePaint)
                fillPaint.color = 0xFFEF4444.toInt()
                for (side in intArrayOf(-1, 1)) {
                    val left = side * r * 0.96f - r * 0.11f
                    tempRect.set(left, -r * 0.22f, left + r * 0.22f, r * 0.20f)
                    canvas.drawRoundRect(tempRect, 12f, 12f, fillPaint)
                }
            }
            "nightcap" -> {
                canvas.translate(lx * 0.4f, -r * 0.84f)
                fillPaint.color = 0xFF6366F1.toInt()
                tempPath.reset()
                tempPath.moveTo(-r * 0.48f, r * 0.04f)
                tempPath.quadTo(0f, -r * 0.72f, r * 0.65f, -r * 0.15f)
                tempPath.quadTo(r * 0.15f, -r * 0.12f, r * 0.48f, r * 0.04f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(r * 0.66f, -r * 0.14f, r * 0.11f, fillPaint)
            }
            "chai" -> {
                val cx = r * 0.74f
                val cy = r * 0.44f + sin(t * 3f) * 4f
                fillPaint.color = 0xFFF8FAFC.toInt()
                tempRect.set(cx - r * 0.16f, cy - r * 0.16f, cx + r * 0.16f, cy + r * 0.16f)
                canvas.drawRoundRect(tempRect, 9f, 9f, fillPaint)
                fillPaint.color = 0xFFB45309.toInt()
                canvas.drawRect(cx - r * 0.13f, cy - r * 0.12f, cx + r * 0.13f, cy - r * 0.04f, fillPaint)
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

    private fun drawParticles(canvas: Canvas, dt: Float) {
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 90f * dt
            p.life -= p.decay * dt
            if (p.life <= 0f) {
                particles.removeAt(i)
                continue
            }
            textPaint.alpha = (p.life.coerceIn(0f, 1f) * 255f).toInt()
            textPaint.textSize = p.size
            canvas.drawText(p.symbol, p.x, p.y, textPaint)
        }
        textPaint.alpha = 255
    }
}
