package com.orbi.pet

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import org.json.JSONObject
import java.io.File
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
 * Enclosed Garbhagriha: carved sanctum, live-weather jharokha, seated deity,
 * aarti routine, diyas, bells, pushpa varsha and shayan curtains.
 * Static walls and the deity are cached bitmaps; only small props move.
 */
class OrbiTempleScene {

    enum class Phase { DARSHAN, MORNING_AARTI, BHOG, SANDHYA_AARTI, NIGHT_BHOG, SHAYAN }

    companion object {
        const val DEFAULT_MORNING = 360   // 06:00 AM
        const val DEFAULT_NOON = 720      // 12:00 PM
        const val DEFAULT_EVENING = 1110  // 06:30 PM
        const val DEFAULT_SHAYAN = 1260   // 09:00 PM

        fun photoFile(dir: File, deity: String): File = File(dir, "temple_photo_$deity.png")
    }

    /** Folder that holds user-chosen deity photos (app private storage). */
    var imageDir: File? = null

    /** Called when the user answers the home-screen aarti sound question. */
    var onSoundAnswer: ((key: String, yes: Boolean) -> Unit)? = null

    private var deity = "ganesh"
    private var phaseOverride = "auto"
    private var effects = "ask"
    private var morningMin = DEFAULT_MORNING
    private var noonMin = DEFAULT_NOON
    private var eveningMin = DEFAULT_EVENING
    private var shayanMin = DEFAULT_SHAYAN
    private var answerKey = ""
    private var answerYes = false
    private var photoStamp = 0L

    private var phase = Phase.DARSHAN
    private var phaseClock = 0f
    private var audioDirty = false
    private var firstFrame = true
    private var hourNow = 12
    private var dayNow = 1
    private var session = ""
    private var silentSession = ""
    private var pillSeconds = 0f

    // Shayan animation: the deity lies down first, then the curtains close.
    private var lie = 0f
    private var curtain = 0f
    private var wakeTimer = 0f
    private var demoShayanTimer = 0f
    private var tapGlow = 0f

    // Live interactive deity gaze, nod, blinking, blessing mudra & autonomous gestures!
    private var lookX = 0f
    private var lookY = 0f
    private var targetLookX = 0f
    private var targetLookY = 0f
    private var lookHoldTimer = 0f
    private var headTiltDeg = 0f
    private var targetHeadTiltDeg = 0f
    private var nodPhase = 0f
    private var blinkTimer = 3.8f
    private var isBlinking = false
    private var blessingPulse = 0f
    private var blissCloseTimer = 0f
    private var gestureTimer = 5.0f
    private var statusToast = ""
    private var statusToastTimer = 0f
    private var aartiWelcomeTimer = 0f

    private class SacredMote {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var life = 0f
        var size = 4f
    }

    private val sacredMotes = Array(20) { SacredMote() }

    private class Petal {
        var active = false
        var x = 0f
        var y = 0f
        var vy = 0f
        var sway = 0f
        var rot = 0f
        var spin = 0f
        var size = 0f
        var color = 0
    }

    private val rng = Random(29)
    private val petalColors = intArrayOf(0xFFFFA726.toInt(), 0xFFFF7043.toInt(), 0xFFF06292.toInt(), 0xFFFFD54F.toInt(), 0xFFFFF8E1.toInt())
    private val petals = Array(70) { Petal() }
    private var petalClock = 0f

    private val diyaLit = BooleanArray(6) { it == 2 || it == 3 }
    private val diyaX = floatArrayOf(0.09f, 0.21f, 0.34f, 0.66f, 0.79f, 0.91f)
    private val diyaY = floatArrayOf(0.885f, 0.840f, 0.870f, 0.870f, 0.840f, 0.885f)

    private val bellX = floatArrayOf(0.10f, 0.25f, 0.75f, 0.90f)
    private val bellLen = floatArrayOf(0.185f, 0.125f, 0.125f, 0.185f)
    private val bellAmp = FloatArray(4)
    private val bellPhase = FloatArray(4)

    private val pillYes = RectF()
    private val pillNo = RectF()
    private var pillVisible = false

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val path = Path()
    private val rect = RectF()
    private val window = Path()

    private val art = OrbiDeityArt()
    private var wallBmp: Bitmap? = null
    private var seatBmp: Bitmap? = null
    private var bodyBmp: Bitmap? = null
    private var headBmp: Bitmap? = null
    private var reclineBmp: Bitmap? = null
    private var artFor = ""
    private var photoLoadedStamp = -1L
    private var photoBmp: Bitmap? = null
    private var photoKey = ""
    private var glowShader: RadialGradient? = null
    private var haloShader: RadialGradient? = null
    private var curtainShader: LinearGradient? = null
    private var curtainShaderW = -1f
    private var skyShader: LinearGradient? = null
    private var skyMode = ""
    private var skyWeather = ""

    private var w = 0f
    private var h = 0f
    private var unit = 0f      // sanctum width
    private var floorY = 0f
    private var seatY = 0f
    private var artScale = 0f

    // ------------------------------------------------------------------ config

    fun applyConfig(obj: JSONObject) {
        val newDeity = obj.optString("templeDeity", "ganesh")
        if (newDeity != deity) {
            deity = newDeity
            lie = 0f
            curtain = 0f
            wakeTimer = 0f
        }
        val newOverride = obj.optString("templePhase", "auto")
        if (newOverride != phaseOverride) {
            phaseOverride = newOverride
            wakeTimer = 0f
            demoShayanTimer = 0f
            phaseClock = 0f
        }
        effects = obj.optString("templeEffects", "ask")
        morningMin = obj.optInt("templeMorning", DEFAULT_MORNING)
        noonMin = obj.optInt("templeNoon", DEFAULT_NOON)
        eveningMin = obj.optInt("templeEvening", DEFAULT_EVENING)
        shayanMin = obj.optInt("templeShayan", DEFAULT_SHAYAN)
        answerKey = obj.optString("templeAnswerKey", "")
        answerYes = obj.optBoolean("templeAnswerYes", false)
        photoStamp = obj.optLong("templePhotoStamp", 0L)
        phaseClock = 0f
        audioDirty = true
    }

    /** Called when the screen becomes visible again. */
    fun onShown() {
        firstFrame = true
        phaseClock = 0f
        wakeTimer = 0f
    }

    // ------------------------------------------------------------------ routine

    private fun computePhase(): Phase {
        val cal = Calendar.getInstance()
        hourNow = cal.get(Calendar.HOUR_OF_DAY)
        dayNow = cal.get(Calendar.DAY_OF_YEAR)
        if (demoShayanTimer > 0f) return Phase.SHAYAN
        when (phaseOverride) {
            "morning" -> return Phase.MORNING_AARTI
            "bhog" -> return Phase.BHOG
            "sandhya" -> return Phase.SANDHYA_AARTI
            "night" -> return Phase.NIGHT_BHOG
            "shayan" -> return Phase.SHAYAN
            "darshan" -> return Phase.DARSHAN
        }
        val m = hourNow * 60 + cal.get(Calendar.MINUTE)
        val asleep = if (shayanMin > morningMin) m >= shayanMin || m < morningMin else m >= shayanMin && m < morningMin
        return when {
            asleep -> Phase.SHAYAN
            m >= morningMin && m < morningMin + 90 -> Phase.MORNING_AARTI
            m >= eveningMin && m < eveningMin + 90 -> Phase.SANDHYA_AARTI
            m >= shayanMin - 60 && m < shayanMin -> Phase.NIGHT_BHOG
            m >= noonMin && m < noonMin + 90 -> Phase.BHOG
            else -> Phase.DARSHAN
        }
    }

    private fun isAartiPhase(p: Phase) = p == Phase.MORNING_AARTI || p == Phase.SANDHYA_AARTI

    private fun isAarti() = isAartiPhase(phase)

    private fun sessionKey(p: Phase): String = "$dayNow-${p.name}-$phaseOverride"

    fun wantsAartiSound(): Boolean {
        val p = computePhase()
        if (!isAartiPhase(p)) return false
        return when (effects) {
            "on" -> true
            "off" -> false
            else -> answerYes && answerKey == sessionKey(p)
        }
    }

    fun consumeAudioDirty(): Boolean {
        val d = audioDirty
        audioDirty = false
        return d
    }

    fun frameIntervalMs(): Long {
        val lying = lie > 0.01f && lie < 0.99f
        val sleepingNow = phase == Phase.SHAYAN && curtain > 0.99f && wakeTimer <= 0f
        val moving = lying || abs(curtain - curtainTarget()) > 0.01f || bellAmp.any { it > 2f } ||
            tapGlow > 0f || blessingPulse > 0.05f || nodPhase > 0.01f || lookHoldTimer > 0f ||
            aartiWelcomeTimer > 0f
        val ambient = isAarti() || petals.any { it.active } || sacredMotes.any { it.active }
        return OrbiPerformanceProfile.frameIntervalMs(
            active = moving,
            sleeping = sleepingNow,
            subtleAmbient = ambient
        )
    }

    private fun curtainTarget(): Float = if (phase == Phase.SHAYAN && wakeTimer <= 0f && lie > 0.97f) 1f else 0f

    // ------------------------------------------------------------------ interaction

    private fun lookAt(x: Float, y: Float, hold: Float = 2.4f) {
        if (w <= 0f || h <= 0f) return
        val faceX = w * 0.5f
        val faceY = seatY - 680f * artScale
        val dx = ((x - faceX) / max(120f, w * 0.42f)).coerceIn(-1f, 1f)
        val dy = ((y - faceY) / max(120f, h * 0.36f)).coerceIn(-1f, 1f)
        targetLookX = dx
        targetLookY = dy
        targetHeadTiltDeg = (dx * 4.5f).coerceIn(-4.5f, 4.5f)
        lookHoldTimer = hold
    }

    private fun triggerBlessing(toast: String, closeBriefly: Boolean = false, sparkleX: Float = w * 0.5f, sparkleY: Float = seatY - 430f * artScale) {
        blessingPulse = 1f
        nodPhase = 1f
        tapGlow = max(tapGlow, 0.85f)
        if (closeBriefly) blissCloseTimer = 0.65f
        if (toast.isNotEmpty()) {
            statusToast = toast
            statusToastTimer = 2.8f
        }
        spawnSacredMotes(sparkleX, sparkleY, if (OrbiPerformanceProfile.isEco()) 4 else 8)
    }

    private fun spawnSacredMotes(cx: Float, cy: Float, count: Int) {
        var made = 0
        for (m in sacredMotes) {
            if (m.active) continue
            val ang = (-PI.toFloat() * 0.5f) + (rng.nextFloat() - 0.5f) * 2.5f
            val spd = unit * (0.06f + rng.nextFloat() * 0.10f)
            m.active = true
            m.x = cx + (rng.nextFloat() - 0.5f) * unit * 0.12f
            m.y = cy + (rng.nextFloat() - 0.5f) * unit * 0.08f
            m.vx = cos(ang) * spd
            m.vy = sin(ang) * spd - unit * 0.03f
            m.life = 1f
            m.size = unit * (0.008f + rng.nextFloat() * 0.009f)
            made++
            if (made >= count) return
        }
    }

    fun onPointerMove(x: Float, y: Float) {
        if (w <= 0f || (phase == Phase.SHAYAN && curtain > 0.4f && wakeTimer <= 0f)) return
        lookAt(x, y, hold = 1.6f)
    }

    fun onTap(x: Float, y: Float) {
        if (w <= 0f) return

        if (pillVisible && (pillYes.contains(x, y) || pillNo.contains(x, y))) {
            answerKey = session
            answerYes = pillYes.contains(x, y)
            pillVisible = false
            audioDirty = true
            onSoundAnswer?.invoke(answerKey, answerYes)
            triggerBlessing(if (answerYes) "🔔 Aarti Audio ON" else "🔇 Aarti Silent", sparkleX = x, sparkleY = y)
            return
        }

        // Darshan: any touch during shayan raises the curtains on a seated, smiling deity.
        if (phase == Phase.SHAYAN) {
            if (curtain > 0.2f || lie > 0.2f) {
                if (curtain > 0.6f) lie = 0f
                demoShayanTimer = 0f
                if (phaseOverride == "auto" || phaseOverride == "shayan") wakeTimer = 24f
                phaseClock = 0f
                lookAt(x, y, 2.8f)
                triggerBlessing("🙏 Shubh Darshan", sparkleX = w * 0.5f, sparkleY = seatY - 450f * artScale)
                return
            }
            wakeTimer = 24f
        }

        // Always look toward where the devotee tapped!
        lookAt(x, y, 2.6f)

        // 1. Check bells
        for (i in bellX.indices) {
            val bx = bellX[i] * w
            val by = bellLen[i] * h
            if (hypot(x - bx, y - by) < unit * 0.11f) {
                bellAmp[i] = 17f
                bellPhase[i] = 0f
                triggerBlessing("🔔 Ghanti • Ashirwad", sparkleX = bx, sparkleY = by)
                return
            }
        }
        // 2. Check diyas
        for (i in diyaX.indices) {
            val dx = diyaX[i] * w
            val dy = diyaY[i] * h
            if (hypot(x - dx, y - dy) < unit * 0.085f) {
                diyaLit[i] = true
                tapGlow = 0.85f
                triggerBlessing("🪔 Deep Jyoti", sparkleX = dx, sparkleY = dy)
                return
            }
        }
        // 3. Check direct deity touch for serene Ashirwad blessing!
        val deityCenterY = seatY - 480f * artScale
        if (abs(x - w * 0.5f) < unit * 0.34f && y > seatY - 980f * artScale && y < seatY) {
            triggerBlessing("🙏 Shubh Ashirwad", closeBriefly = true, sparkleX = w * 0.5f, sparkleY = deityCenterY)
            shower(w * 0.5f, h * 0.16f, if (OrbiPerformanceProfile.isEco()) 8 else 18)
            return
        }
        // 4. Anywhere else on screen: gentle look, nod, blessing ripple, and Pushpa Varsha!
        triggerBlessing("🌸 Pushpa Varsha", sparkleX = x, sparkleY = y)
        shower(x, y, if (OrbiPerformanceProfile.isEco()) 7 else 14)
    }

    fun quickAction(action: String) {
        // any action other than the curtain button first gives darshan
        if (action != "sleep" && phase == Phase.SHAYAN && wakeTimer <= 0f) {
            if (curtain > 0.6f) lie = 0f
            demoShayanTimer = 0f
            wakeTimer = 24f
            phaseClock = 0f
        }
        when (action) {
            "flip" -> {
                for (i in bellAmp.indices) {
                    bellAmp[i] = 16f
                    bellPhase[i] = i * 0.7f
                }
                lookAt(w * 0.25f, h * 0.15f, 2.0f)
                triggerBlessing("🔔 Aarti Ghanti")
            }
            "sleep" -> {
                if (phase == Phase.SHAYAN && wakeTimer <= 0f) {
                    demoShayanTimer = 0f
                    wakeTimer = 24f
                    if (curtain > 0.6f) lie = 0f
                    triggerBlessing("🙏 Darshan Khula")
                } else {
                    wakeTimer = 0f
                    demoShayanTimer = 14f
                    statusToast = "🌙 Shayan Vishram"
                    statusToastTimer = 2.6f
                }
                phaseClock = 0f
            }
            "love" -> {
                for (i in diyaLit.indices) diyaLit[i] = true
                lookAt(w * 0.5f, h * 0.85f, 2.0f)
                triggerBlessing("🪔 Sarva Deep", closeBriefly = true)
                shower(w * 0.5f, h * 0.26f, if (OrbiPerformanceProfile.isEco()) 8 else 16)
            }
            else -> {
                triggerBlessing("🌸 Pushpa Varsha", closeBriefly = true)
                shower(w * 0.5f, h * 0.16f, if (OrbiPerformanceProfile.isEco()) 12 else 28)
            }
        }
    }

    private fun shower(x: Float, y: Float, count: Int) {
        val cap = OrbiPerformanceProfile.maxTemplePetalsToDraw()
        var activeCount = petals.count { it.active }
        var made = 0
        for (p in petals) {
            if (p.active) continue
            if (activeCount >= cap) return
            p.active = true
            p.x = x + (rng.nextFloat() - 0.5f) * unit * 0.45f
            p.y = y - rng.nextFloat() * unit * 0.14f
            p.vy = unit * (0.09f + rng.nextFloat() * 0.09f)
            p.sway = rng.nextFloat() * 6.28f
            p.rot = rng.nextFloat() * 360f
            p.spin = (rng.nextFloat() - 0.5f) * 90f
            p.size = unit * (0.011f + rng.nextFloat() * 0.010f)
            p.color = petalColors[rng.nextInt(petalColors.size)]
            made++
            activeCount++
            if (made >= count) return
        }
    }

    private fun damp(a: Float, b: Float, rate: Float, dt: Float): Float =
        a + (b - a) * (1f - exp(-rate * dt))

    // ------------------------------------------------------------------ frame

    fun render(canvas: Canvas, width: Float, height: Float, t: Float, dt: Float, weather: String, lightningFlash: Float) {
        if (width != w || height != h) layout(width, height)

        phaseClock -= dt
        if (phaseClock <= 0f) {
            phaseClock = 1f
            val before = phase
            phase = computePhase()
            session = sessionKey(phase)
            if (before != phase || firstFrame) {
                audioDirty = true
                if (isAarti()) {
                    for (i in diyaLit.indices) diyaLit[i] = true
                    aartiWelcomeTimer = 6.0f
                    for (i in bellAmp.indices) {
                        bellAmp[i] = max(bellAmp[i], 13f)
                        bellPhase[i] = i * 0.55f
                    }
                    triggerBlessing(
                        if (phase == Phase.MORNING_AARTI) "🌅 Subah Aarti • Suprabhat" else "🪔 Sandhya Aarti",
                        closeBriefly = false
                    )
                    shower(w * 0.5f, h * 0.12f, if (OrbiPerformanceProfile.isEco()) 8 else 18)
                } else if (phase == Phase.BHOG) {
                    statusToast = "🍛 Dopahar Bhog"
                    statusToastTimer = 3.2f
                    lookAt(w * 0.5f, floorY + h * 0.05f, 3.5f)
                } else if (phase == Phase.SHAYAN) {
                    // only the two night lamps stay on once the deity rests
                    for (i in diyaLit.indices) diyaLit[i] = i == 2 || i == 3
                }
            }
        }
        if (firstFrame) {
            firstFrame = false
            if (phase == Phase.SHAYAN) {
                lie = 1f
                curtain = 1f
            }
        }

        if (wakeTimer > 0f) wakeTimer = max(0f, wakeTimer - dt)
        if (demoShayanTimer > 0f) {
            demoShayanTimer = max(0f, demoShayanTimer - dt)
            if (demoShayanTimer <= 0f) phaseClock = 0f
        }
        if (tapGlow > 0f) tapGlow = max(0f, tapGlow - dt * 1.1f)
        if (blessingPulse > 0f) blessingPulse = max(0f, blessingPulse - dt * 0.72f)
        if (nodPhase > 0f) nodPhase = max(0f, nodPhase - dt * 1.35f)
        if (blissCloseTimer > 0f) blissCloseTimer = max(0f, blissCloseTimer - dt)
        if (statusToastTimer > 0f) statusToastTimer = max(0f, statusToastTimer - dt)
        if (aartiWelcomeTimer > 0f) aartiWelcomeTimer = max(0f, aartiWelcomeTimer - dt)

        val sleeping = phase == Phase.SHAYAN && wakeTimer <= 0f
        // Natural blinking + autonomous serene gestures when awake!
        if (!sleeping && curtain < 0.25f) {
            blinkTimer -= dt
            if (blinkTimer <= 0f) {
                isBlinking = !isBlinking
                blinkTimer = if (isBlinking) 0.16f else (3.4f + rng.nextFloat() * 3.0f)
            }
            if (lookHoldTimer > 0f) {
                lookHoldTimer -= dt
            } else if (isAarti() && lie < 0.05f) {
                // Follow the orbiting aarti thali gracefully!
                val a = t * 1.35f
                targetLookX = (cos(a) * 0.65f).coerceIn(-0.8f, 0.8f)
                targetLookY = (0.28f + sin(a) * 0.35f).coerceIn(-0.4f, 0.85f)
                targetHeadTiltDeg = targetLookX * 3.0f
            } else if (phase == Phase.BHOG || phase == Phase.NIGHT_BHOG) {
                targetLookX = sin(t * 0.5f) * 0.18f
                targetLookY = 0.52f
                targetHeadTiltDeg = sin(t * 0.4f) * 1.5f
            } else {
                targetLookX = damp(targetLookX, 0f, 1.8f, dt)
                targetLookY = damp(targetLookY, 0f, 1.8f, dt)
                targetHeadTiltDeg = damp(targetHeadTiltDeg, 0f, 1.8f, dt)
            }

            gestureTimer -= dt
            if (gestureTimer <= 0f) {
                gestureTimer = if (isAarti()) 4.6f + rng.nextFloat() * 2.5f else 6.0f + rng.nextFloat() * 4.0f
                val roll = rng.nextFloat()
                when {
                    roll < 0.42f -> {
                        // Autonomous calm Abhaya Ashirwad blessing!
                        triggerBlessing("", closeBriefly = false)
                    }
                    roll < 0.72f -> {
                        // Look gently toward a bell or diya
                        val lookLeft = rng.nextBoolean()
                        targetLookX = if (lookLeft) -0.75f else 0.75f
                        targetLookY = if (rng.nextBoolean()) -0.25f else 0.45f
                        targetHeadTiltDeg = targetLookX * 3.4f
                        lookHoldTimer = 2.0f
                    }
                    else -> {
                        // Serene nod with momentary bliss blink
                        nodPhase = 0.9f
                        blissCloseTimer = 0.55f
                        if (phase == Phase.BHOG) {
                            spawnSacredMotes(w * 0.5f, floorY + h * 0.03f, 4)
                        }
                    }
                }
            }
        }
        lookX = damp(lookX, targetLookX, 5.2f, dt)
        lookY = damp(lookY, targetLookY, 5.2f, dt)
        headTiltDeg = damp(headTiltDeg, targetHeadTiltDeg, 4.5f, dt)

        // Lie down slowly; sit up only once hidden or once the curtain is already open.
        if (sleeping) {
            lie = min(1f, lie + dt / 2.6f)
        } else if (curtain < 0.02f || curtain > 0.9f) {
            lie = if (curtain > 0.9f) 0f else max(0f, lie - dt / 1.2f)
        }
        val target = curtainTarget()
        curtain = if (target > curtain) min(target, curtain + dt / 2.4f) else max(target, curtain - dt / 1.8f)

        // opaque base first: no black flashes, ever
        canvas.drawColor(0xFF1A0E14.toInt())

        if (curtain < 0.995f) drawJharokhaSky(canvas, t, weather, lightningFlash)
        ensureWall()
        wallBmp?.let {
            rect.set(0f, 0f, w, h)
            canvas.drawBitmap(it, null, rect, bmpPaint)
        }
        drawDimming(canvas)
        drawDeity(canvas, t)
        if (curtain < 0.9f) {
            if (phase == Phase.BHOG || phase == Phase.NIGHT_BHOG) drawBhogThali(canvas)
            drawIncense(canvas, t)
            if (isAarti() && lie < 0.05f) drawAartiThali(canvas, t)
        }
        drawSacredMotes(canvas, dt)
        drawCurtains(canvas, t)
        drawDiyas(canvas, t)
        drawBells(canvas, dt)
        drawPetals(canvas, dt)
        drawShayanCaption(canvas)
        drawStatusToast(canvas)
        drawSoundPill(canvas, dt)
        fill.shader = null
        fill.alpha = 255
    }

    private fun layout(width: Float, height: Float) {
        w = width
        h = height
        unit = min(w, h * 0.66f)
        floorY = h * 0.76f
        seatY = h * 0.755f
        artScale = min(unit * 0.84f / 1000f, h * 0.54f / 1100f)
        val cx = w * 0.5f

        // arched window behind the deity
        val half = unit * 0.34f
        val top = h * 0.17f
        val bottom = h * 0.66f
        val spring = top + half * 0.9f
        window.reset()
        window.moveTo(cx - half, bottom)
        window.lineTo(cx - half, spring)
        window.cubicTo(cx - half, spring - half * 0.45f, cx - half * 0.42f, top + half * 0.22f, cx, top)
        window.cubicTo(cx + half * 0.42f, top + half * 0.22f, cx + half, spring - half * 0.45f, cx + half, spring)
        window.lineTo(cx + half, bottom)
        window.close()

        glowShader = RadialGradient(
            0f, 0f, 100f,
            intArrayOf(0x66FFD27A, 0x26FFB347, 0x00FFB347),
            floatArrayOf(0.0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        haloShader = RadialGradient(
            0f, 0f, 100f,
            intArrayOf(0xB0FFF0B8.toInt(), 0x70FFC857, 0x00FFC857),
            floatArrayOf(0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        dropWall()
        dropArt()
        photoKey = ""
        skyMode = ""
        curtainShaderW = -1f
    }

    // ------------------------------------------------------------------ jharokha (live sky)

    private fun currentSkyMode(): String = when (phase) {
        Phase.MORNING_AARTI -> "sunrise"
        Phase.SANDHYA_AARTI -> "sunset"
        Phase.NIGHT_BHOG, Phase.SHAYAN -> "night"
        Phase.BHOG -> "day"
        Phase.DARSHAN -> when (hourNow) {
            in 5..7 -> "sunrise"
            in 8..16 -> "day"
            in 17..19 -> "sunset"
            else -> "night"
        }
    }

    private fun drawJharokhaSky(canvas: Canvas, t: Float, weather: String, lightningFlash: Float) {
        val mode = currentSkyMode()
        val wet = weather == "rain" || weather == "storm"
        if (mode != skyMode || weather != skyWeather) {
            skyMode = mode
            skyWeather = weather
            var top = when (mode) {
                "sunrise" -> 0xFF5B6CB8.toInt()
                "day" -> 0xFF4FA8E8.toInt()
                "sunset" -> 0xFF4A2D6E.toInt()
                else -> 0xFF0B1238.toInt()
            }
            var bottom = when (mode) {
                "sunrise" -> 0xFFFFC27A.toInt()
                "day" -> 0xFFC9ECFF.toInt()
                "sunset" -> 0xFFFF8A4C.toInt()
                else -> 0xFF27356E.toInt()
            }
            if (wet || weather == "fog" || weather == "cloudy" || weather == "snow") {
                val grey = if (mode == "night") 0xFF252B3E.toInt() else 0xFF8C9AAE.toInt()
                val k = if (weather == "storm") 0.8f else if (weather == "cloudy") 0.35f else 0.6f
                top = mix(top, grey, k)
                bottom = mix(bottom, grey, k * 0.6f)
            }
            skyShader = LinearGradient(0f, h * 0.17f, 0f, h * 0.66f, top, bottom, Shader.TileMode.CLAMP)
        }

        canvas.save()
        canvas.clipPath(window)
        val cx = w * 0.5f
        val half = unit * 0.34f
        fill.color = 0xFF000000.toInt()
        fill.shader = skyShader
        canvas.drawRect(cx - half, h * 0.17f, cx + half, h * 0.66f, fill)
        fill.shader = null

        val clear = weather == "sunny" || weather == "cloudy"
        if (mode == "night") {
            if (clear) {
                for (i in 0 until 26) {
                    val sx = cx - half + ((i * 73) % 101) / 101f * half * 2f
                    val sy = h * 0.18f + ((i * 37) % 89) / 89f * h * 0.24f
                    val tw = 0.55f + 0.45f * sin(t * 1.3f + i)
                    fill.color = Color.argb((tw * 210f).toInt(), 255, 250, 230)
                    canvas.drawCircle(sx, sy, unit * 0.0028f, fill)
                }
            }
            if (!wet) {
                val mx = cx + half * 0.56f
                val my = h * 0.17f + half * 0.85f
                fill.color = 0x33DCE8FF
                canvas.drawCircle(mx, my, unit * 0.075f, fill)
                fill.color = 0xFFF4F1E0.toInt()
                canvas.drawCircle(mx, my, unit * 0.040f, fill)
                fill.color = 0x33808AA8
                canvas.drawCircle(mx - unit * 0.012f, my - unit * 0.008f, unit * 0.010f, fill)
            }
        } else if (clear) {
            val low = mode != "day"
            val sx = cx + half * (if (mode == "sunset") -0.55f else 0.55f)
            val sy = if (low) h * 0.42f else h * 0.17f + half * 0.8f
            fill.color = 0x44FFE08A
            canvas.drawCircle(sx, sy, unit * (0.095f + 0.004f * sin(t)), fill)
            fill.color = if (mode == "sunset") 0xFFFFA04A.toInt() else 0xFFFFE27A.toInt()
            canvas.drawCircle(sx, sy, unit * 0.048f, fill)
        }

        if (weather != "sunny") {
            fill.color = if (mode == "night") 0x66606C90 else if (wet) 0xBBD3DBE8.toInt() else 0xCCFFFFFF.toInt()
            val u = unit
            for (i in 0 until 3) {
                val drift = ((t * 0.008f * (i + 1) + i * 0.37f) % 1.3f) - 0.15f
                val px = cx - half + drift * half * 2f
                val py = h * (0.25f + i * 0.07f)
                path.reset()
                path.moveTo(px - u * 0.07f, py + u * 0.022f)
                path.cubicTo(px - u * 0.11f, py + u * 0.016f, px - u * 0.08f, py - u * 0.030f, px - u * 0.035f, py - u * 0.016f)
                path.cubicTo(px - u * 0.025f, py - u * 0.062f, px + u * 0.050f, py - u * 0.066f, px + u * 0.058f, py - u * 0.020f)
                path.cubicTo(px + u * 0.105f, py - u * 0.036f, px + u * 0.130f, py + u * 0.022f, px + u * 0.082f, py + u * 0.022f)
                path.close()
                canvas.drawPath(path, fill)
            }
        }

        // distant temple shikhara and hills
        fill.color = if (mode == "night") 0xFF121A3C.toInt() else 0x885B5A86.toInt()
        val base = h * 0.66f
        path.reset()
        path.moveTo(cx - half, base)
        path.lineTo(cx - half, h * 0.55f)
        path.quadTo(cx - half * 0.5f, h * 0.49f, cx - half * 0.1f, h * 0.56f)
        path.quadTo(cx + half * 0.4f, h * 0.51f, cx + half, h * 0.55f)
        path.lineTo(cx + half, base)
        path.close()
        canvas.drawPath(path, fill)
        path.reset()
        val tx = cx - half * 0.70f
        path.moveTo(tx - unit * 0.05f, h * 0.57f)
        path.quadTo(tx - unit * 0.035f, h * 0.47f, tx, h * 0.43f)
        path.quadTo(tx + unit * 0.035f, h * 0.47f, tx + unit * 0.05f, h * 0.57f)
        path.close()
        canvas.drawPath(path, fill)
        fill.color = 0xFFFF9F1C.toInt()
        path.reset()
        path.moveTo(tx, h * 0.405f)
        path.lineTo(tx + unit * 0.045f + sin(t * 3f) * unit * 0.004f, h * 0.413f)
        path.lineTo(tx, h * 0.422f)
        path.close()
        canvas.drawPath(path, fill)
        line.color = 0xFFE8D6A8.toInt()
        line.strokeWidth = unit * 0.004f
        canvas.drawLine(tx, h * 0.43f, tx, h * 0.405f, line)

        if (wet) {
            line.color = 0x99CFE6FF.toInt()
            line.strokeWidth = unit * 0.0035f
            for (i in 0 until 34) {
                val px = cx - half + ((i * 61) % 97) / 97f * half * 2f
                val py = h * 0.17f + ((t * (0.75f + (i % 5) * 0.08f) + i * 0.137f) % 1f) * h * 0.49f
                canvas.drawLine(px, py, px - unit * 0.008f, py + unit * 0.034f, line)
            }
        } else if (weather == "snow") {
            fill.color = 0xDDFFFFFF.toInt()
            for (i in 0 until 30) {
                val px = cx - half + ((i * 61) % 97) / 97f * half * 2f + sin(t + i) * unit * 0.012f
                val py = h * 0.17f + ((t * 0.07f + i * 0.137f) % 1f) * h * 0.49f
                canvas.drawCircle(px, py, unit * 0.006f, fill)
            }
        }
        if (weather == "fog") {
            fill.color = 0x44E6EEF8
            for (i in 0 until 3) {
                val y = h * (0.42f + i * 0.08f) + sin(t * 0.3f + i) * unit * 0.02f
                rect.set(cx - half * 1.3f, y, cx + half * 1.3f, y + h * 0.05f)
                canvas.drawOval(rect, fill)
            }
        }
        if (weather == "storm" && lightningFlash > 0.04f) {
            fill.color = Color.argb((min(1f, lightningFlash) * 42f).toInt(), 224, 242, 254)
            canvas.drawRect(cx - half, h * 0.17f, cx + half, h * 0.66f, fill)
        }
        canvas.restore()
        fill.alpha = 255
    }

    private fun mix(a: Int, b: Int, k: Float): Int = Color.argb(
        255,
        (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
    )

    // ------------------------------------------------------------------ cached walls

    private fun dropWall() {
        wallBmp?.recycle()
        wallBmp = null
    }

    private fun ensureWall() {
        if (wallBmp != null) return
        val scale = min(1f, 960f / max(w, 1f))
        val bmp = Bitmap.createBitmap(max(1, (w * scale).toInt()), max(1, (h * scale).toInt()), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(scale, scale)
        fill.color = 0xFF000000.toInt()
        paintWall(c)
        wallBmp = bmp
    }

    private fun paintWall(c: Canvas) {
        val cx = w * 0.5f
        val half = unit * 0.34f

        // wall with the window cut out of it
        c.save()
        c.clipOutPath(window)
        fill.shader = LinearGradient(0f, 0f, 0f, floorY, 0xFF3B1722.toInt(), 0xFF7A3A2A.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, floorY, fill)
        fill.shader = null
        line.color = 0x22000000
        line.strokeWidth = unit * 0.004f
        var row = 0
        var y = 0f
        val bh = unit * 0.11f
        while (y < floorY) {
            c.drawLine(0f, y, w, y, line)
            var x = if (row % 2 == 0) 0f else unit * 0.11f
            while (x < w) {
                c.drawLine(x, y, x, min(y + bh, floorY), line)
                x += unit * 0.22f
            }
            y += bh
            row++
        }
        c.restore()

        // carved window frame
        line.color = 0xFF5A2E12.toInt()
        line.strokeWidth = unit * 0.055f
        c.drawPath(window, line)
        line.color = 0xFFD99A3C.toInt()
        line.strokeWidth = unit * 0.028f
        c.drawPath(window, line)
        line.color = 0xFFFFE2A0.toInt()
        line.strokeWidth = unit * 0.006f
        c.drawPath(window, line)
        fill.color = 0xFFD99A3C.toInt()
        rect.set(cx - half - unit * 0.05f, h * 0.655f, cx + half + unit * 0.05f, h * 0.677f)
        c.drawRoundRect(rect, unit * 0.01f, unit * 0.01f, fill)

        // kalash above the arch
        fill.color = 0xFFF2C14E.toInt()
        c.drawCircle(cx, h * 0.17f - unit * 0.048f, unit * 0.026f, fill)
        rect.set(cx - unit * 0.035f, h * 0.17f - unit * 0.028f, cx + unit * 0.035f, h * 0.17f - unit * 0.012f)
        c.drawOval(rect, fill)
        fill.color = 0xFF2F8F5B.toInt()
        for (s in intArrayOf(-1, 1)) {
            rect.set(cx + s * unit * 0.022f - unit * 0.016f, h * 0.17f - unit * 0.082f, cx + s * unit * 0.022f + unit * 0.016f, h * 0.17f - unit * 0.064f)
            c.drawOval(rect, fill)
        }

        // pillars: screen edges, plus an inner pair when there is room
        val pw = unit * 0.105f
        pillar(c, pw * 0.55f, pw)
        pillar(c, w - pw * 0.55f, pw)
        if (w > unit * 1.35f) {
            pillar(c, cx - unit * 0.58f, pw)
            pillar(c, cx + unit * 0.58f, pw)
        }

        // toran: mango leaves and marigold
        val ty = h * 0.045f
        line.color = 0xFF6B3F14.toInt()
        line.strokeWidth = unit * 0.008f
        c.drawLine(0f, ty, w, ty, line)
        val step = unit * 0.07f
        var i = 0
        var x = step * 0.5f
        while (x < w) {
            val drop = if (i % 2 == 0) unit * 0.075f else unit * 0.052f
            fill.color = if (i % 2 == 0) 0xFF2E7D46.toInt() else 0xFF45A05C.toInt()
            path.reset()
            path.moveTo(x, ty)
            path.quadTo(x - step * 0.42f, ty + drop * 0.45f, x, ty + drop)
            path.quadTo(x + step * 0.42f, ty + drop * 0.45f, x, ty)
            path.close()
            c.drawPath(path, fill)
            fill.color = 0xFFFF9800.toInt()
            c.drawCircle(x + step * 0.5f, ty + unit * 0.006f, unit * 0.018f, fill)
            fill.color = 0xFFFFC93C.toInt()
            c.drawCircle(x + step * 0.5f, ty + unit * 0.006f, unit * 0.008f, fill)
            x += step
            i++
        }

        // reflective stone floor with perspective tiles
        fill.shader = LinearGradient(0f, floorY, 0f, h, 0xFF9C6A4A.toInt(), 0xFF2A1512.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, floorY, w, h, fill)
        fill.shader = null
        line.color = 0x30FFE0B0
        line.strokeWidth = unit * 0.004f
        for (k in -9..9) c.drawLine(cx + k * unit * 0.11f, floorY, cx + k * unit * 0.34f, h, line)
        var fy = floorY
        var gap = h * 0.018f
        while (fy < h) {
            c.drawLine(0f, fy, w, fy, line)
            fy += gap
            gap *= 1.35f
        }
        // soft reflection of the sanctum arch
        fill.color = 0x1CFFD99A
        rect.set(cx - half, floorY + h * 0.012f, cx + half, floorY + h * 0.15f)
        c.drawOval(rect, fill)

        // raised platform (chauki) under the deity
        fill.color = 0xFF6E3116.toInt()
        rect.set(cx - unit * 0.40f, seatY, cx + unit * 0.40f, floorY + h * 0.035f)
        c.drawRoundRect(rect, unit * 0.014f, unit * 0.014f, fill)
        fill.color = 0xFFD99A3C.toInt()
        rect.set(cx - unit * 0.415f, seatY - unit * 0.004f, cx + unit * 0.415f, seatY + unit * 0.02f)
        c.drawRoundRect(rect, unit * 0.008f, unit * 0.008f, fill)
        for (k in -6..6) c.drawCircle(cx + k * unit * 0.058f, seatY + (floorY + h * 0.035f - seatY) * 0.62f, unit * 0.009f, fill)
    }

    private fun pillar(c: Canvas, px: Float, pw: Float) {
        val half = pw * 0.5f
        fill.shader = LinearGradient(
            px - half, 0f, px + half, 0f,
            intArrayOf(0xFF6E4A34.toInt(), 0xFFE0BC8C.toInt(), 0xFF7A523A.toInt()),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(px - half * 0.72f, h * 0.05f, px + half * 0.72f, floorY, fill)
        for (band in floatArrayOf(0.07f, 0.22f, 0.50f, 0.67f, 0.735f)) {
            rect.set(px - half, h * band, px + half, h * band + unit * 0.032f)
            c.drawRoundRect(rect, unit * 0.010f, unit * 0.010f, fill)
        }
        fill.shader = null
        line.color = 0x66482A18
        line.strokeWidth = unit * 0.004f
        for (k in -1..1) c.drawLine(px + k * half * 0.36f, h * 0.27f, px + k * half * 0.36f, h * 0.49f, line)
        fill.color = 0xFF8C5A38.toInt()
        for (band in floatArrayOf(0.14f, 0.585f)) {
            for (a in 0 until 8) {
                val ang = a * PI.toFloat() / 4f
                c.drawCircle(px + cos(ang) * half * 0.42f, h * band + sin(ang) * half * 0.42f, half * 0.13f, fill)
            }
            c.drawCircle(px, h * band, half * 0.18f, fill)
        }
    }

    private fun drawDimming(canvas: Canvas) {
        val alpha = when (phase) {
            Phase.SHAYAN -> 120
            Phase.NIGHT_BHOG -> 80
            Phase.SANDHYA_AARTI -> 45
            Phase.MORNING_AARTI -> 25
            else -> 0
        }
        if (alpha > 0) {
            fill.color = Color.argb(alpha, 14, 6, 24)
            canvas.save()
            canvas.clipOutPath(window)
            canvas.drawRect(0f, 0f, w, h, fill)
            canvas.restore()
        }
        fill.alpha = 255
    }

    // ------------------------------------------------------------------ deity

    private fun ensurePhoto(): Bitmap? {
        if (photoKey == deity && photoLoadedStamp == photoStamp) return photoBmp
        photoKey = deity
        photoLoadedStamp = photoStamp
        photoBmp?.recycle()
        photoBmp = null
        val dir = imageDir ?: return null
        val file = photoFile(dir, deity)
        if (file.exists()) photoBmp = BitmapFactory.decodeFile(file.absolutePath)
        return photoBmp
    }

    private fun dropArt() {
        seatBmp?.recycle()
        bodyBmp?.recycle()
        headBmp?.recycle()
        reclineBmp?.recycle()
        seatBmp = null
        bodyBmp = null
        headBmp = null
        reclineBmp = null
    }

    /** New transparent bitmap for one art layer; (originX, originY) is art point 0,0. */
    private fun layer(unitsW: Float, unitsH: Float, originX: Float, originY: Float, paintLayer: (Canvas) -> Unit): Bitmap {
        val k = min(artScale, 1f)
        val bmp = Bitmap.createBitmap(max(1, (unitsW * k).toInt()), max(1, (unitsH * k).toInt()), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(k, k)
        c.translate(originX, originY)
        paintLayer(c)
        return bmp
    }

    private fun drawGlow(canvas: Canvas, x: Float, y: Float, radius: Float, shader: RadialGradient?, alpha: Int) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius / 100f, radius / 100f)
        fill.shader = shader
        fill.alpha = alpha.coerceIn(0, 255)
        canvas.drawCircle(0f, 0f, 100f, fill)
        fill.shader = null
        fill.alpha = 255
        canvas.restore()
    }

    private fun ramp(v: Float, from: Float, to: Float): Float = ((v - from) / (to - from)).coerceIn(0f, 1f)

    private fun drawArtLayer(canvas: Canvas, bmp: Bitmap, l: Float, t: Float, r: Float, b: Float, alpha: Float) {
        if (alpha <= 0.004f) return
        rect.set(l, t, r, b)
        bmpPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bmp, null, rect, bmpPaint)
        bmpPaint.alpha = 255
    }

    private fun drawDeity(canvas: Canvas, t: Float) {
        if (curtain > 0.995f) return
        val cx = w * 0.5f
        val s = artScale
        val photo = ensurePhoto()
        val breathe = 0.5f + 0.5f * sin(t * 1.1f)
        val nodOffsetY = sin(nodPhase * PI.toFloat()) * 14f * s
        val boostGlow = blessingPulse * 0.25f + (if (isAarti()) 0.14f else 0f) + tapGlow * 0.12f

        if (photo != null) {
            val boxW = 640f * s
            val boxH = 900f * s
            val k = min(boxW / photo.width, boxH / photo.height)
            val pw = photo.width * k
            val ph = photo.height * k
            drawGlow(
                canvas, cx, seatY - ph * 0.55f,
                boxW * (0.82f + 0.03f * breathe + boostGlow * 0.4f),
                haloShader, (215 + boostGlow * 40f).toInt().coerceIn(0, 255)
            )
            canvas.save()
            canvas.translate(cx, seatY - ph * 0.5f - 24f * s + nodOffsetY * 0.5f)
            canvas.rotate(headTiltDeg * 0.35f)
            drawArtLayer(canvas, photo, -pw / 2f, -ph / 2f, pw / 2f, ph / 2f, 1f)
            line.color = 0xFFF2C14E.toInt()
            line.strokeWidth = 22f * s
            canvas.drawRoundRect(rect, 20f * s, 20f * s, line)
            canvas.restore()
            if (blessingPulse > 0.04f) {
                line.color = Color.argb((blessingPulse * 140f).toInt(), 255, 232, 160)
                line.strokeWidth = 5f * s
                canvas.drawCircle(cx, seatY - ph * 0.5f, (260f + (1f - blessingPulse) * 260f) * s, line)
            }
            return
        }

        if (artFor != deity) {
            dropArt()
            artFor = deity
        }
        val ease = lie * lie * (3f - 2f * lie)
        val halo = 1f - ramp(ease, 0f, 0.6f)
        if (halo > 0f) {
            drawGlow(
                canvas, cx, seatY - 670f * s,
                (350f + 16f * breathe + boostGlow * 130f) * s,
                haloShader, (halo * (225f + boostGlow * 30f)).toInt().coerceIn(0, 255)
            )
            // Expanding blessing aura ring on tap / 6 AM aarti!
            if (blessingPulse > 0.05f && !OrbiPerformanceProfile.isEco()) {
                line.color = Color.argb((halo * blessingPulse * 155f).toInt(), 255, 232, 150)
                line.strokeWidth = 6f * s
                canvas.drawCircle(cx, seatY - 640f * s, (260f + (1f - blessingPulse) * 290f) * s, line)
            }
            line.color = Color.argb((halo * (135f + boostGlow * 90f)).toInt().coerceIn(0, 255), 255, 214, 120)
            line.strokeWidth = 7f * s
            val raySpeed = if (isAarti() || blessingPulse > 0.2f) 0.14f else 0.03f
            for (i in 0 until 24) {
                val a = i * PI.toFloat() / 12f + t * raySpeed
                canvas.drawLine(
                    cx + cos(a) * 300f * s, seatY - 670f * s + sin(a) * 300f * s,
                    cx + cos(a) * (340f + boostGlow * 55f) * s, seatY - 670f * s + sin(a) * (340f + boostGlow * 55f) * s, line
                )
            }
        }

        if (ease < 0.86f) {
            val eyesClosed = ease > 0.04f || isBlinking || blissCloseTimer > 0f
            val bodyAlpha = 1f - ramp(ease, 0.35f, 0.62f)
            val seat = seatBmp ?: layer(1080f, 810f, 540f, 760f) { art.drawSeatLayer(it, deity) }.also { seatBmp = it }
            drawArtLayer(canvas, seat, cx - 540f * s, seatY - 760f * s, cx + 540f * s, seatY + 50f * s, 1f - ramp(ease, 0.45f, 0.85f))

            val body = bodyBmp ?: layer(1000f, 1150f, 500f, 1100f) { art.drawFigureBodyOnly(it, deity) }.also { bodyBmp = it }
            val head = headBmp ?: layer(680f, 660f, 340f, 1080f) { art.drawHeadNoEyes(it, deity) }.also { headBmp = it }

            // lean back towards the pillow while fading into the resting pose
            val tilt = ramp(ease, 0.05f, 0.7f)
            val breathScaleY = 1f + 0.010f * sin(t * 1.15f)
            canvas.save()
            canvas.translate(cx - 140f * s * tilt, seatY - 200f * s + 50f * s * tilt)
            canvas.rotate(-34f * tilt)
            canvas.scale(1f, breathScaleY)

            // Draw torso + limbs
            drawArtLayer(canvas, body, -500f * s, -900f * s, 500f * s, 250f * s, bodyAlpha)

            // Dynamic abhaya blessing palm glow & subtle lift!
            if (ease < 0.1f && blessingPulse > 0.02f) {
                canvas.save()
                canvas.translate(0f, 200f * s)
                canvas.scale(s, s)
                val lift = sin(blessingPulse * PI.toFloat()) * 18f
                art.drawDynamicBlessingGlow(canvas, deity, blessingPulse, lift)
                canvas.restore()
            }

            // Head & crown layer rotates/nods gently toward taps, bells, diyas, or aarti thali!
            canvas.save()
            canvas.translate(0f, -400f * s + nodOffsetY)
            canvas.rotate(headTiltDeg * (1f - tilt))
            canvas.translate(0f, 400f * s)
            drawArtLayer(canvas, head, -340f * s, -880f * s, 340f * s, -220f * s, bodyAlpha)

            // Crisp live gaze eyes & serene blinking right over the head layer!
            if (bodyAlpha > 0.05f) {
                canvas.save()
                canvas.translate(0f, 200f * s)
                canvas.scale(s, s)
                art.drawLiveEyes(canvas, deity, lookX, lookY, eyesClosed, blessingPulse)
                canvas.restore()
            }
            canvas.restore()

            // Respectful deity-specific divine accent sparkles
            if (ease < 0.08f && (blessingPulse > 0.1f || isAarti())) {
                drawDeitySacredAccent(canvas, t, s)
            }

            canvas.restore()
        }

        if (ease > 0.42f) {
            val rest = reclineBmp ?: layer(1260f, 760f, 630f, 720f) { art.drawRecline(it, deity) }.also { reclineBmp = it }
            val rs = min(s, w / 1270f)
            // Subtle peaceful breathing while resting
            canvas.save()
            canvas.translate(cx, seatY)
            canvas.scale(1f, 1f + 0.008f * sin(t * 0.9f))
            drawArtLayer(canvas, rest, -630f * rs, -720f * rs, 630f * rs, 40f * rs, ramp(ease, 0.42f, 0.74f))
            canvas.restore()
        }
    }

    private fun drawDeitySacredAccent(canvas: Canvas, t: Float, s: Float) {
        val pulse = max(blessingPulse, if (isAarti()) 0.35f + 0.25f * sin(t * 2.4f) else 0f)
        if (pulse <= 0.05f) return
        val a = (pulse.coerceIn(0f, 1f) * 180f).toInt()
        when (deity) {
            "narayan", "durga" -> {
                // Soft golden halo spin around Sudarshan Chakra
                val cx = (if (deity == "narayan") -305f else -285f) * s
                val cy = (if (deity == "narayan") -512f else -600f) * s
                line.color = Color.argb(a, 255, 224, 110)
                line.strokeWidth = 5f * s
                canvas.save()
                canvas.translate(cx, cy)
                canvas.rotate(t * 90f)
                canvas.drawArc(-62f * s, -62f * s, 62f * s, 62f * s, 0f, 110f, false, line)
                canvas.drawArc(-62f * s, -62f * s, 62f * s, 62f * s, 180f, 110f, false, line)
                canvas.restore()
            }
            "lakshmi" -> {
                // Gentle golden lotus/coin shimmer drifting from varada mudra
                fill.color = Color.argb(a, 255, 222, 100)
                for (i in 0..3) {
                    val p = (t * 0.8f + i * 0.25f) % 1f
                    canvas.drawCircle((-215f + sin(p * 6f + i) * 28f) * s, (-100f + p * 180f) * s, (8f + (1f - p) * 6f) * s, fill)
                }
            }
            "krishna", "saraswati" -> {
                // Subtle golden musical sparkles drifting from flute / veena
                text.color = Color.argb(a, 255, 232, 150)
                text.textSize = 42f * s
                val drift = (t * 0.65f) % 1f
                canvas.drawText("♪", (240f + sin(t * 2f) * 20f) * s, (-380f - drift * 120f) * s, text)
            }
        }
    }

    // ------------------------------------------------------------------ offerings

    private fun drawBhogThali(canvas: Canvas) {
        val cx = w * 0.5f
        val y = floorY + h * 0.052f
        val u = unit
        fill.color = 0xFF9A6A1C.toInt()
        rect.set(cx - u * 0.17f, y - u * 0.030f, cx + u * 0.17f, y + u * 0.052f)
        canvas.drawOval(rect, fill)
        fill.color = 0xFFF2C14E.toInt()
        rect.set(cx - u * 0.155f, y - u * 0.030f, cx + u * 0.155f, y + u * 0.038f)
        canvas.drawOval(rect, fill)

        when (deity) {
            "ganesh" -> for (i in -2..2) modakAt(canvas, cx + i * u * 0.052f, y - abs(i) * u * -0.003f, u * 0.028f)
            "hanuman" -> for (i in -2..2) ball(canvas, cx + i * u * 0.052f, y - u * 0.012f, u * 0.026f, 0xFFF29A1F.toInt())
            "krishna" -> {
                pot(canvas, cx - u * 0.065f, y, u * 0.045f, 0xFFFFF8E7.toInt())
                fruit(canvas, cx + u * 0.04f, y, u)
                leaf(canvas, cx - u * 0.065f, y - u * 0.055f, u * 0.022f)
            }
            "lakshmi", "saraswati" -> {
                pot(canvas, cx - u * 0.06f, y, u * 0.042f, if (deity == "lakshmi") 0xFFFFF3D6.toInt() else 0xFFFFD54F.toInt())
                for (i in 0..2) ball(canvas, cx + u * (0.025f + i * 0.042f), y - u * 0.008f, u * 0.022f, 0xFFFFD54F.toInt())
            }
            "shiv" -> {
                fruit(canvas, cx - u * 0.03f, y, u)
                for (i in -1..1) leaf(canvas, cx + u * 0.075f + i * u * 0.022f, y - u * 0.01f - (1 - abs(i)) * u * 0.016f, u * 0.022f)
            }
            else -> {
                fruit(canvas, cx - u * 0.04f, y, u)
                ball(canvas, cx + u * 0.075f, y - u * 0.008f, u * 0.024f, 0xFFF2A93B.toInt())
                if (deity != "durga") leaf(canvas, cx + u * 0.075f, y - u * 0.040f, u * 0.020f)
            }
        }
    }

    private fun ball(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        c.drawCircle(x, y, r, fill)
        fill.color = 0x55FFFFFF
        c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.32f, fill)
    }

    private fun fruit(c: Canvas, x: Float, y: Float, u: Float) {
        ball(c, x - u * 0.038f, y - u * 0.012f, u * 0.028f, 0xFFD84343.toInt())
        ball(c, x + u * 0.018f, y - u * 0.014f, u * 0.029f, 0xFFFF9F2E.toInt())
        ball(c, x - u * 0.010f, y - u * 0.042f, u * 0.023f, 0xFF8BC34A.toInt())
    }

    private fun modakAt(c: Canvas, x: Float, y: Float, r: Float) {
        fill.color = 0xFFFFF0C2.toInt()
        path.reset()
        path.moveTo(x, y - r * 1.7f)
        path.cubicTo(x + r * 0.3f, y - r * 0.8f, x + r * 1.2f, y - r * 0.5f, x + r, y + r * 0.2f)
        path.quadTo(x, y + r * 0.9f, x - r, y + r * 0.2f)
        path.cubicTo(x - r * 1.2f, y - r * 0.5f, x - r * 0.3f, y - r * 0.8f, x, y - r * 1.7f)
        path.close()
        c.drawPath(path, fill)
        line.color = 0xFFC9973A.toInt()
        line.strokeWidth = r * 0.12f
        c.drawPath(path, line)
    }

    private fun pot(c: Canvas, x: Float, y: Float, r: Float, content: Int) {
        fill.color = 0xFFB5562F.toInt()
        rect.set(x - r, y - r * 1.1f, x + r, y + r * 0.45f)
        c.drawOval(rect, fill)
        fill.color = content
        rect.set(x - r * 0.72f, y - r * 1.28f, x + r * 0.72f, y - r * 0.72f)
        c.drawOval(rect, fill)
    }

    private fun leaf(c: Canvas, x: Float, y: Float, r: Float) {
        fill.color = 0xFF2E8B4A.toInt()
        path.reset()
        path.moveTo(x, y - r)
        path.quadTo(x + r * 0.9f, y, x, y + r)
        path.quadTo(x - r * 0.9f, y, x, y - r)
        path.close()
        c.drawPath(path, fill)
    }

    private fun drawIncense(canvas: Canvas, t: Float) {
        val cx = w * 0.5f
        for (k in 0..1) {
            val side = k * 2 - 1
            val x = cx + side * unit * 0.37f
            val base = floorY + h * 0.012f
            fill.color = 0xFFD99A3C.toInt()
            rect.set(x - unit * 0.024f, base, x + unit * 0.024f, base + unit * 0.02f)
            canvas.drawOval(rect, fill)
            line.color = 0xFF6B3F22.toInt()
            line.strokeWidth = unit * 0.004f
            val tipY = base - unit * 0.10f
            canvas.drawLine(x, base, x, tipY, line)
            fill.color = 0xFFFF7A2E.toInt()
            canvas.drawCircle(x, tipY, unit * 0.005f, fill)
            line.strokeWidth = unit * 0.009f
            var px = x
            var py = tipY
            for (i in 1..12) {
                val ny = tipY - i * unit * 0.028f
                val nx = x + sin(t * 0.9f + i * 0.55f + side) * unit * 0.0035f * i
                line.color = Color.argb((95 * (1f - i / 13f)).toInt(), 235, 232, 240)
                canvas.drawLine(px, py, nx, ny, line)
                px = nx
                py = ny
            }
        }
    }

    private fun flame(c: Canvas, x: Float, y: Float, s: Float, t: Float, seed: Float) {
        val f = 1f + 0.09f * sin(t * 9f + seed) + 0.05f * sin(t * 17f + seed * 2f)
        val lean = sin(t * 3f + seed) * s * 0.12f
        fill.color = 0xFFFF8F1F.toInt()
        path.reset()
        path.moveTo(x + lean, y - s * 2.1f * f)
        path.cubicTo(x + s * 0.95f, y - s * 0.8f, x + s * 0.6f, y, x, y)
        path.cubicTo(x - s * 0.6f, y, x - s * 0.95f, y - s * 0.8f, x + lean, y - s * 2.1f * f)
        path.close()
        c.drawPath(path, fill)
        fill.color = 0xFFFFF3B0.toInt()
        rect.set(x - s * 0.28f, y - s * 1.05f * f, x + s * 0.28f, y - s * 0.12f)
        c.drawOval(rect, fill)
    }

    private fun drawAartiThali(canvas: Canvas, t: Float) {
        // slow clockwise circle in front of the deity
        val a = t * 1.35f
        val x = w * 0.5f + cos(a) * unit * 0.19f
        val y = seatY - 250f * artScale + sin(a) * unit * 0.14f
        drawGlow(canvas, x, y - unit * 0.035f, unit * 0.15f, glowShader, 255)
        fill.color = 0xFF9A6A1C.toInt()
        rect.set(x - unit * 0.085f, y - unit * 0.018f, x + unit * 0.085f, y + unit * 0.032f)
        canvas.drawOval(rect, fill)
        fill.color = 0xFFF2C14E.toInt()
        rect.set(x - unit * 0.076f, y - unit * 0.018f, x + unit * 0.076f, y + unit * 0.022f)
        canvas.drawOval(rect, fill)
        ball(canvas, x - unit * 0.048f, y, unit * 0.011f, 0xFFC62833.toInt())
        ball(canvas, x + unit * 0.048f, y, unit * 0.011f, 0xFFFF9F2E.toInt())
        flame(canvas, x, y - unit * 0.004f, unit * 0.022f, t, 1f)
        flame(canvas, x - unit * 0.024f, y + unit * 0.004f, unit * 0.013f, t, 3f)
        flame(canvas, x + unit * 0.024f, y + unit * 0.004f, unit * 0.013f, t, 5f)
    }

    private fun drawDiyas(canvas: Canvas, t: Float) {
        val s = unit * 0.042f
        for (i in diyaX.indices) {
            val x = diyaX[i] * w
            val y = diyaY[i] * h
            if (diyaLit[i]) drawGlow(canvas, x, y - s, s * 3.3f, glowShader, 235 + (20f * sin(t * 7f + i)).toInt())
            fill.color = 0xFF9A6A1C.toInt()
            path.reset()
            path.moveTo(x - s, y)
            path.quadTo(x, y + s * 1.15f, x + s, y)
            path.lineTo(x + s * 1.32f, y - s * 0.22f)
            path.lineTo(x - s, y)
            path.close()
            canvas.drawPath(path, fill)
            fill.color = 0xFFF2C14E.toInt()
            rect.set(x - s, y - s * 0.26f, x + s, y + s * 0.22f)
            canvas.drawOval(rect, fill)
            fill.color = 0xFF6B3A0E.toInt()
            rect.set(x - s * 0.68f, y - s * 0.15f, x + s * 0.68f, y + s * 0.11f)
            canvas.drawOval(rect, fill)
            if (diyaLit[i]) {
                flame(canvas, x + s * 0.55f, y - s * 0.08f, s * 0.42f, t, i * 1.7f)
            } else {
                line.color = 0xFFEFE3C2.toInt()
                line.strokeWidth = s * 0.12f
                canvas.drawLine(x, y, x + s * 0.55f, y - s * 0.3f, line)
            }
        }
    }

    private fun drawBells(canvas: Canvas, dt: Float) {
        val s = unit * 0.05f
        for (i in bellX.indices) {
            bellPhase[i] += dt * 5.2f
            bellAmp[i] *= exp(-dt * 0.9f)
            val idle = if (isAarti()) 3.5f else 0.6f
            val angle = sin(bellPhase[i]) * max(bellAmp[i], idle)
            val x = bellX[i] * w
            val len = bellLen[i] * h - h * 0.045f
            canvas.save()
            canvas.translate(x, h * 0.045f)
            canvas.rotate(angle)
            line.color = 0xFFB9893A.toInt()
            line.strokeWidth = s * 0.14f
            canvas.drawLine(0f, 0f, 0f, len - s, line)
            fill.color = 0xFFD99A2B.toInt()
            path.reset()
            path.moveTo(-s * 0.3f, len - s)
            path.cubicTo(-s * 0.95f, len - s * 0.8f, -s * 0.55f, len + s * 0.45f, -s * 1.12f, len + s * 0.75f)
            path.lineTo(s * 1.12f, len + s * 0.75f)
            path.cubicTo(s * 0.55f, len + s * 0.45f, s * 0.95f, len - s * 0.8f, s * 0.3f, len - s)
            path.close()
            canvas.drawPath(path, fill)
            fill.color = 0xFFFFE29A.toInt()
            rect.set(-s * 0.48f, len - s * 0.62f, -s * 0.18f, len + s * 0.3f)
            canvas.drawOval(rect, fill)
            fill.color = 0xFF9A6A1C.toInt()
            rect.set(-s * 1.18f, len + s * 0.62f, s * 1.18f, len + s * 0.92f)
            canvas.drawRoundRect(rect, s * 0.15f, s * 0.15f, fill)
            canvas.drawCircle(0f, len + s * 1.14f, s * 0.24f, fill)
            canvas.restore()
        }
    }

    private fun drawPetals(canvas: Canvas, dt: Float) {
        if (phase == Phase.MORNING_AARTI) {
            petalClock -= dt
            if (petalClock <= 0f) {
                petalClock = 0.32f
                shower(w * (0.3f + rng.nextFloat() * 0.4f), h * 0.12f, 1)
            }
        }
        for (p in petals) {
            if (!p.active) continue
            p.y += p.vy * dt
            p.sway += dt * 1.6f
            p.rot += p.spin * dt
            if (p.y > floorY + h * 0.12f) {
                p.active = false
                continue
            }
            canvas.save()
            canvas.translate(p.x + sin(p.sway) * unit * 0.02f, p.y)
            canvas.rotate(p.rot)
            fill.color = p.color
            rect.set(-p.size, -p.size * 0.58f, p.size, p.size * 0.58f)
            canvas.drawOval(rect, fill)
            canvas.restore()
        }
    }

    // ------------------------------------------------------------------ curtains

    private fun drawCurtains(canvas: Canvas, t: Float) {
        val cx = w * 0.5f
        val top = h * 0.085f
        val bottom = floorY + h * 0.045f
        val reach = unit * 0.50f
        val c = curtain * curtain * (3f - 2f * curtain)

        if (curtainShaderW != unit) {
            curtainShaderW = unit
            curtainShader = LinearGradient(
                0f, 0f, unit * 0.11f, 0f,
                intArrayOf(0xFF7A0F22.toInt(), 0xFFC22440.toInt(), 0xFF7A0F22.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.REPEAT
            )
        }

        if (c > 0.005f) {
            for (k in 0..1) {
                val side = k * 2 - 1
                val outer = cx + side * (reach + unit * 0.02f)
                // open = gathered and lifted at the side, closed = meeting in the middle
                val inner = outer - side * (unit * 0.07f + c * (reach - unit * 0.05f))
                val hem = top + (bottom - top) * (0.30f + 0.70f * min(1f, c * 1.25f))
                val sway = sin(t * 0.8f + side) * unit * 0.006f * (1f - c * 0.6f)
                path.reset()
                path.moveTo(outer, top)
                path.lineTo(inner, top)
                path.cubicTo(
                    inner + side * sway, top + (hem - top) * 0.45f,
                    inner - side * unit * 0.012f * c, top + (hem - top) * 0.80f,
                    inner + side * sway, hem
                )
                path.quadTo((inner + outer) * 0.5f, hem + unit * 0.035f, outer, hem - unit * 0.01f)
                path.close()
                fill.color = 0xFF000000.toInt()
                fill.shader = curtainShader
                canvas.drawPath(path, fill)
                fill.shader = null
                line.color = 0xFFF2C14E.toInt()
                line.strokeWidth = unit * 0.012f
                canvas.drawPath(path, line)
                if (c > 0.9f) {
                    fill.color = 0xFFF2C14E.toInt()
                    canvas.drawCircle(inner + side * unit * 0.02f, top + (hem - top) * 0.55f, unit * 0.012f, fill)
                }
            }
        }

        // valance stays at the top of the sanctum
        fill.color = 0xFF8E1630.toInt()
        val left = cx - reach - unit * 0.035f
        val span = (reach + unit * 0.035f) * 2f
        canvas.drawRect(left, top - unit * 0.022f, left + span, top + unit * 0.012f, fill)
        for (i in 0 until 7) {
            val a = left + span * i / 7f
            val b = left + span * (i + 1) / 7f
            path.reset()
            path.moveTo(a, top + unit * 0.010f)
            path.quadTo((a + b) * 0.5f, top + unit * 0.078f, b, top + unit * 0.010f)
            path.close()
            canvas.drawPath(path, fill)
            line.color = 0xFFF2C14E.toInt()
            line.strokeWidth = unit * 0.006f
            canvas.drawPath(path, line)
        }
        line.color = 0xFFF2C14E.toInt()
        line.strokeWidth = unit * 0.012f
        canvas.drawLine(left, top - unit * 0.022f, left + span, top - unit * 0.022f, line)
    }

    private fun drawShayanCaption(canvas: Canvas) {
        if (curtain < 0.97f) return
        val cx = w * 0.5f
        val y = h * 0.62f
        fill.color = 0xB31B0F24.toInt()
        rect.set(cx - unit * 0.40f, y - unit * 0.048f, cx + unit * 0.40f, y + unit * 0.042f)
        canvas.drawRoundRect(rect, unit * 0.045f, unit * 0.045f, fill)
        text.color = 0xFFFFE9A6.toInt()
        text.textSize = unit * 0.036f
        canvas.drawText("🌙 Shayan: darshan ke liye touch karein", cx, y + unit * 0.010f, text)
    }

    private fun drawSacredMotes(canvas: Canvas, dt: Float) {
        for (m in sacredMotes) {
            if (!m.active) continue
            m.x += m.vx * dt
            m.y += m.vy * dt
            m.vy -= unit * 0.02f * dt
            m.life -= dt * 0.9f
            if (m.life <= 0f) { m.active = false; continue }
            val a = (m.life.coerceIn(0f, 1f) * 235f).toInt()
            fill.color = Color.argb(a / 2, 255, 224, 130)
            canvas.drawCircle(m.x, m.y, m.size * 2.2f * m.life, fill)
            fill.color = Color.argb(a, 255, 250, 215)
            canvas.drawCircle(m.x, m.y, m.size * m.life, fill)
        }
    }

    private fun drawStatusToast(canvas: Canvas) {
        if (statusToastTimer <= 0f || statusToast.isEmpty()) return
        val alpha = min(1f, statusToastTimer * 1.4f)
        val cx = w * 0.5f
        val y = h * 0.125f
        text.textSize = unit * 0.035f
        val pw = max(unit * 0.42f, text.measureText(statusToast) + unit * 0.09f)
        val ph = unit * 0.072f
        fill.color = Color.argb((alpha * 200f).toInt(), 28, 14, 34)
        rect.set(cx - pw * 0.5f, y - ph * 0.5f, cx + pw * 0.5f, y + ph * 0.5f)
        canvas.drawRoundRect(rect, ph * 0.5f, ph * 0.5f, fill)
        line.color = Color.argb((alpha * 190f).toInt(), 242, 193, 78)
        line.strokeWidth = unit * 0.004f
        canvas.drawRoundRect(rect, ph * 0.5f, ph * 0.5f, line)
        text.color = Color.argb((alpha * 255f).toInt(), 255, 240, 195)
        canvas.drawText(statusToast, cx, y + ph * 0.16f, text)
    }

    // ------------------------------------------------------------------ home screen sound question

    private fun drawSoundPill(canvas: Canvas, dt: Float) {
        pillVisible = effects == "ask" && isAarti() && answerKey != session && silentSession != session
        if (!pillVisible) {
            pillSeconds = 0f
            return
        }
        // no answer means stay silent: the question leaves on its own
        pillSeconds += dt
        if (pillSeconds > 45f) {
            silentSession = session
            pillVisible = false
            return
        }
        val cx = w * 0.5f
        val pw = unit * 0.76f
        val ph = unit * 0.17f
        // above the launcher dock so it is never hidden behind app icons
        val top = min(h * 0.772f, h - ph - unit * 0.02f)
        rect.set(cx - pw / 2f, top, cx + pw / 2f, top + ph)
        fill.color = 0xEE1B0F24.toInt()
        canvas.drawRoundRect(rect, ph * 0.3f, ph * 0.3f, fill)
        line.color = 0xFFFFD43B.toInt()
        line.strokeWidth = unit * 0.004f
        canvas.drawRoundRect(rect, ph * 0.3f, ph * 0.3f, line)

        text.color = 0xFFFFF4D6.toInt()
        text.textSize = ph * 0.23f
        canvas.drawText("🔔 Aarti ki ghanti-shankh bajayein?", cx, top + ph * 0.34f, text)

        pillYes.set(cx - pw * 0.38f, top + ph * 0.48f, cx - pw * 0.04f, top + ph * 0.90f)
        pillNo.set(cx + pw * 0.04f, top + ph * 0.48f, cx + pw * 0.38f, top + ph * 0.90f)
        fill.color = 0xFFFFD43B.toInt()
        canvas.drawRoundRect(pillYes, ph * 0.2f, ph * 0.2f, fill)
        fill.color = 0xFF3A2C4A.toInt()
        canvas.drawRoundRect(pillNo, ph * 0.2f, ph * 0.2f, fill)
        text.color = 0xFF1B0F24.toInt()
        canvas.drawText("Haan", pillYes.centerX(), pillYes.centerY() + ph * 0.08f, text)
        text.color = 0xFFE9DFF5.toInt()
        canvas.drawText("Nahi", pillNo.centerX(), pillNo.centerY() + ph * 0.08f, text)
    }

    fun release() {
        dropWall()
        dropArt()
        photoBmp?.recycle()
        photoBmp = null
        photoKey = ""
    }
}
