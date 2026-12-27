package com.orbi.pet

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class OrbiCreatureRenderer {

    data class PetPalette(
        val key: String,
        val main: Int,
        val light: Int,
        val dark: Int,
        val belly: Int,
        val cheek: Int
    )

    data class DrawParams(
        val petType: String,
        val gender: String,
        val vibe: String,
        val skin: String,
        val uiStyle: String,
        val accessory: String,
        val weather: String,       // sunny | cloudy | rain | storm | snow | fog
        val season: String,        // spring | summer | monsoon | winter
        val orbiLimbsEnabled: Boolean,
        val fullBodyRoam: Boolean,
        val auraGlow: Boolean,
        val sleeping: Boolean,
        val isBlinking: Boolean,
        val mood: String,
        val lookX: Float,
        val lookY: Float,
        val cx: Float,
        val cy: Float,
        val radius: Float,
        val groundY: Float,
        val squashX: Float,
        val squashY: Float,
        val tiltDeg: Float,
        val spinAngleDeg: Float,
        val walkPhase: Float,
        val walkSpeedNorm: Float,  // 0 = idle, 1 = walking briskly
        val facing: Float,         // +1 right, -1 left
        val limbExtend: Float,     // 0..1 for Orbi spring pop-out limbs
        val pointingSide: Int,     // -1 pointing left, 0 none, +1 pointing right
        val bodyBlend: Float,      // 0..1 smooth torso fade/scale on wake-sleep
        val lightningFlash: Float, // 0..1 storm startle flash
        val timeSec: Float,
        val routineKey: String = "garden_walk",
        val isVisitor: Boolean = false,
        val propSide: Int = 0
    )

    val petNatural = mapOf(
        // Animals
        "orbi" to PetPalette("orbi", 0xFFFFCE3A.toInt(), 0xFFFFF6BF.toInt(), 0xFFD98200.toInt(), 0xFFFFF8DC.toInt(), 0xFFFF7B89.toInt()),
        "dog" to PetPalette("dog", 0xFFD49359.toInt(), 0xFFF7D4AD.toInt(), 0xFF7D481D.toInt(), 0xFFFBF1E0.toInt(), 0xFFFF8890.toInt()),
        "cat" to PetPalette("cat", 0xFFF5A460.toInt(), 0xFFFFDDB8.toInt(), 0xFFAC561B.toInt(), 0xFFFFF5E8.toInt(), 0xFFFF829A.toInt()),
        "bunny" to PetPalette("bunny", 0xFFF5EFEA.toInt(), 0xFFFFFFFF.toInt(), 0xFFC2B2A8.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF90A6.toInt()),
        "panda" to PetPalette("panda", 0xFFF7F9FC.toInt(), 0xFFFFFFFF.toInt(), 0xFFBEC6D4.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF90A6.toInt()),
        "fox" to PetPalette("fox", 0xFFF26B21.toInt(), 0xFFFFAD7A.toInt(), 0xFF9C3304.toInt(), 0xFFFFF6EE.toInt(), 0xFFFF7A90.toInt()),
        "bear" to PetPalette("bear", 0xFF9C623B.toInt(), 0xFFD49A70.toInt(), 0xFF562C12.toInt(), 0xFFEBC3A2.toInt(), 0xFFFF808E.toInt()),
        "frog" to PetPalette("frog", 0xFF55CE5B.toInt(), 0xFFA8F5AA.toInt(), 0xFF1F7827.toInt(), 0xFFDCFCE0.toInt(), 0xFFFF8AA4.toInt()),
        "alien" to PetPalette("alien", 0xFF4ADE80.toInt(), 0xFFBBF7D0.toInt(), 0xFF15803D.toInt(), 0xFFDCFCE7.toInt(), 0xFF67E8F9.toInt()),
        // Birds Variety Pack
        "bird" to PetPalette("bird", 0xFFB07D56.toInt(), 0xFFE2B896.toInt(), 0xFF6E472B.toInt(), 0xFFFFF5EB.toInt(), 0xFFFF8FA3.toInt()),
        "owl" to PetPalette("owl", 0xFF8D6E63.toInt(), 0xFFC9B6AF.toInt(), 0xFF4D342E.toInt(), 0xFFF2ECE9.toInt(), 0xFFFF8A80.toInt()),
        "parrot" to PetPalette("parrot", 0xFF22C55E.toInt(), 0xFF86EFAC.toInt(), 0xFF15803D.toInt(), 0xFFFEF08A.toInt(), 0xFFFF6B8B.toInt()),
        "peacock" to PetPalette("peacock", 0xFF0284C7.toInt(), 0xFF38BDF8.toInt(), 0xFF0C4A6E.toInt(), 0xFF0EA5E9.toInt(), 0xFF7DD3FC.toInt()),
        "eagle" to PetPalette("eagle", 0xFF5D4037.toInt(), 0xFF8D6E63.toInt(), 0xFF2E1E19.toInt(), 0xFFF8FAFC.toInt(), 0xFFE2A87E.toInt()),
        "penguin" to PetPalette("penguin", 0xFF27334A.toInt(), 0xFF53698F.toInt(), 0xFF101624.toInt(), 0xFFF8FAFC.toInt(), 0xFFFF889C.toInt()),
        // Fishes / Ocean Pack
        "clownfish" to PetPalette("clownfish", 0xFFFF6B2B.toInt(), 0xFFFFAD7A.toInt(), 0xFFC2410C.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFB4A2.toInt()),
        "goldfish" to PetPalette("goldfish", 0xFFFFB703.toInt(), 0xFFFFE58F.toInt(), 0xFFD97706.toInt(), 0xFFFFF7D6.toInt(), 0xFFFF8FA3.toInt()),
        "jellyfish" to PetPalette("jellyfish", 0xFFA855F7.toInt(), 0xFFE9D5FF.toInt(), 0xFF6B21A8.toInt(), 0xFFF5D0FE.toInt(), 0xFFFF7EB6.toInt()),
        "dolphin" to PetPalette("dolphin", 0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF0369A1.toInt(), 0xFFF0F9FF.toInt(), 0xFF7DD3FC.toInt())
    )

    val skinPalettes = mapOf(
        "gold" to PetPalette("gold", 0xFFFFD23F.toInt(), 0xFFFFF3A8.toInt(), 0xFFD99100.toInt(), 0xFFFFF7CC.toInt(), 0xFFFF7B89.toInt()),
        "peach" to PetPalette("peach", 0xFFFF9E7D.toInt(), 0xFFFFD2C2.toInt(), 0xFFD96443.toInt(), 0xFFFFEAE3.toInt(), 0xFFFF5C77.toInt()),
        "mint" to PetPalette("mint", 0xFF5CE1A6.toInt(), 0xFFB0F7D6.toInt(), 0xFF239E68.toInt(), 0xFFDCFCEB.toInt(), 0xFFFF7B9C.toInt()),
        "cyan" to PetPalette("cyan", 0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt(), 0xFF0284C7.toInt(), 0xFFE0F2FE.toInt(), 0xFFFF7B9C.toInt()),
        "lavender" to PetPalette("lavender", 0xFFB794F4.toInt(), 0xFFE9D8FD.toInt(), 0xFF7C4DFF.toInt(), 0xFFF3E8FF.toInt(), 0xFFFF7EB6.toInt()),
        "rose" to PetPalette("rose", 0xFFFB7185.toInt(), 0xFFFECDD3.toInt(), 0xFFBE123C.toInt(), 0xFFFFE4E6.toInt(), 0xFFFF4769.toInt()),
        "midnight" to PetPalette("midnight", 0xFFF59E0B.toInt(), 0xFFFDE68A.toInt(), 0xFFB45309.toInt(), 0xFFFEF3C7.toInt(), 0xFFFF758F.toInt())
    )

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val tempPath = Path()
    private val tempRect = RectF()

    private var cachedPalKey = ""
    private var cachedBodyShader: RadialGradient? = null
    private var cachedTorsoShader: RadialGradient? = null
    private var cachedAuraShader: RadialGradient? = null
    private var cachedAlienHaloShader: RadialGradient? = null
    private var cachedAlienBulbShader: RadialGradient? = null

    private val shadowShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x60000000, 0x24000000, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val nightLampShader = RadialGradient(
        0f, 0f, 180f,
        intArrayOf(0x70FFE082, 0x28FFB74D, 0x00FFB74D),
        floatArrayOf(0.10f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val cloudBedShader = LinearGradient(
        0f, -20f, 0f, 38f,
        intArrayOf(0xFFFFFFFF.toInt(), 0xFFCBD5E1.toInt(), 0xFF94A3B8.toInt()),
        floatArrayOf(0f, 0.65f, 1f),
        Shader.TileMode.CLAMP
    )
    private val cushionNightShader = LinearGradient(
        0f, -20f, 0f, 38f,
        intArrayOf(0xFFE0E7FF.toInt(), 0xFFA5B4FC.toInt(), 0xFF6366F1.toInt()),
        floatArrayOf(0f, 0.65f, 1f),
        Shader.TileMode.CLAMP
    )

    fun resolvePalette(petType: String, skin: String): PetPalette {
        if (skin != "natural") {
            skinPalettes[skin]?.let { return it }
        }
        return petNatural[petType] ?: petNatural.getValue("orbi")
    }

    private fun ensureShaders(pal: PetPalette) {
        if (cachedPalKey == pal.key && cachedBodyShader != null) return
        cachedPalKey = pal.key
        // True 3D spherical lighting: bright specular hotspot -> mid -> rich dark core -> soft bounce edge!
        cachedBodyShader = RadialGradient(
            -34f, -38f, 152f,
            intArrayOf(pal.light, pal.main, pal.dark, blendColors(pal.dark, pal.main, 0.35f)),
            floatArrayOf(0.06f, 0.46f, 0.86f, 1.0f),
            Shader.TileMode.CLAMP
        )
        cachedTorsoShader = RadialGradient(
            -18f, -22f, 92f,
            intArrayOf(pal.light, pal.main, pal.dark),
            floatArrayOf(0.08f, 0.56f, 1.0f),
            Shader.TileMode.CLAMP
        )
        val mr = Color.red(pal.main)
        val mg = Color.green(pal.main)
        val mb = Color.blue(pal.main)
        cachedAuraShader = RadialGradient(
            0f, 0f, 180f,
            intArrayOf(
                Color.argb(105, mr, mg, mb),
                Color.argb(42, Color.red(pal.light), Color.green(pal.light), Color.blue(pal.light)),
                Color.argb(0, mr, mg, mb)
            ),
            floatArrayOf(0.18f, 0.60f, 1.0f),
            Shader.TileMode.CLAMP
        )
        cachedAlienHaloShader = RadialGradient(
            0f, 0f, 36f,
            intArrayOf(pal.light, Color.argb(120, mr, mg, mb), Color.argb(0, mr, mg, mb)),
            floatArrayOf(0.18f, 0.55f, 1.0f),
            Shader.TileMode.CLAMP
        )
        cachedAlienBulbShader = RadialGradient(
            -4f, -4f, 15f,
            intArrayOf(Color.WHITE, pal.light, pal.main),
            floatArrayOf(0.0f, 0.45f, 1.0f),
            Shader.TileMode.CLAMP
        )
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        return Color.rgb(
            (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255),
            (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255),
            (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        )
    }

    fun isFish(petType: String): Boolean =
        petType == "clownfish" || petType == "goldfish" || petType == "jellyfish" || petType == "dolphin"

    fun isBird(petType: String): Boolean =
        petType == "bird" || petType == "owl" || petType == "parrot" || petType == "peacock" || petType == "eagle" || petType == "penguin"

    fun drawCreature(canvas: Canvas, p: DrawParams) {
        val pal = resolvePalette(p.petType, p.skin)
        ensureShaders(pal)

        val scale = p.radius / 100f
        val sleepBreath = if (p.sleeping) 1f + sin(p.timeSec * 1.45f) * 0.032f else 1f
        val shiverX = if (!p.sleeping && (p.weather == "snow" || p.season == "winter") && p.mood != "happy") {
            sin(p.timeSec * 14f) * 0.9f * scale
        } else 0f

        val drawX = p.cx + shiverX
        val drawY = p.cy

        fillPaint.alpha = 255
        fillPaint.shader = null
        strokePaint.alpha = 255
        strokePaint.shader = null

        val isClassic = (p.uiStyle == "classic")
        val isModern = (p.uiStyle == "modern")

        // 1. Soft Night-Lamp Warm Glow when sleeping (Classic v4.2 stays ultra-minimal!)
        if (p.sleeping && !isClassic) {
            canvas.save()
            canvas.translate(drawX, drawY + p.radius * 0.15f)
            val lp = 1f + sin(p.timeSec * 1.3f) * 0.04f
            canvas.scale(scale * lp * 1.10f, scale * lp * 1.10f)
            fillPaint.shader = nightLampShader
            canvas.drawCircle(0f, 0f, 180f, fillPaint)
            fillPaint.shader = null
            canvas.restore()
        } else if (p.auraGlow && !p.sleeping && !isClassic && !OrbiPerformanceProfile.isEco()) {
            // 2. Ambient Breathing 3D Aura Ring behind companion (skipped in Eco mode to stay cool)
            val auraPulse = 1f + sin(p.timeSec * 2.1f) * 0.055f
            canvas.save()
            canvas.translate(drawX, drawY)
            canvas.scale(scale * auraPulse, scale * auraPulse)
            fillPaint.shader = cachedAuraShader
            canvas.drawCircle(0f, 0f, 180f, fillPaint)
            fillPaint.shader = null
            canvas.rotate(p.timeSec * 17f)
            strokePaint.color = Color.argb(72, Color.red(pal.light), Color.green(pal.light), Color.blue(pal.light))
            strokePaint.strokeWidth = 2.6f
            tempRect.set(-134f, -134f, 134f, 134f)
            canvas.drawArc(tempRect, 15f, 60f, false, strokePaint)
            canvas.drawArc(tempRect, 195f, 60f, false, strokePaint)
            canvas.restore()
        }

        // 2b. Routine background prop (fluttering butterfly / glowing firefly in garden!)
        if (!p.isVisitor && !p.sleeping) {
            drawRoutineProp(canvas, p, drawX, drawY, p.radius, beforePet = true)
        }

        // 3. Dynamic Ground Contact Shadow
        if (!isFish(p.petType)) {
            val shadowY = if (isClassic || p.sleeping) drawY + p.radius * 1.22f else max(p.groundY, drawY + p.radius * 1.12f)
            val lift = max(0f, shadowY - (drawY + p.radius * 1.10f))
            val shScale = max(0.24f, (0.94f - min(0.45f, lift * 0.0022f)) * scale)
            canvas.save()
            canvas.translate(drawX, shadowY)
            canvas.scale(shScale, shScale * 0.24f)
            fillPaint.shader = shadowShader
            canvas.drawCircle(0f, 0f, 100f, fillPaint)
            fillPaint.shader = null
            canvas.restore()
        }

        // 4. Cozy Cloud / Cushion Bed when Sleeping (Hybrid & Modern only; Classic v4.2 floats cleanly!)
        if (p.sleeping && !isClassic) {
            drawSleepCushion(canvas, drawX, drawY + p.radius * 0.72f, scale, p.timeSec)
        }

        // 5. Fishes / Ocean Pack render via dedicated sleek 3D aquatic rig
        if (isFish(p.petType)) {
            canvas.save()
            canvas.translate(drawX, drawY)
            if (p.spinAngleDeg != 0f) canvas.rotate(p.spinAngleDeg)
            else canvas.rotate(p.tiltDeg + sin(p.timeSec * 2.2f) * 3.5f)
            val flipX = if (p.facing < 0f && p.petType != "jellyfish") -1f else 1f
            canvas.scale(scale * p.squashX * flipX * sleepBreath, scale * p.squashY * (2f - sleepBreath))
            drawAquaticCreature(canvas, p, pal)
            canvas.restore()
            if (!p.isVisitor && !p.sleeping) {
                drawRoutineProp(canvas, p, drawX, drawY, p.radius, beforePet = false)
            }
            return
        }

        // Routine motion accents (exercise jumping bounce, chai sip tilt, lunch munch bob!)
        val exJumpY = if (!p.sleeping && p.routineKey == "exercise" && !p.isVisitor) {
            -abs(sin(p.timeSec * 5.2f)) * p.radius * 0.16f
        } else 0f
        val sipNod = if (!p.sleeping && (p.routineKey == "chai_morning" || p.routineKey == "chai_evening") && !p.isVisitor && sin(p.timeSec * 1.4f) > 0.65f) {
            (sin(p.timeSec * 1.4f) - 0.65f) * 26f * p.facing
        } else 0f
        val munchNod = if (!p.sleeping && p.routineKey == "lunch" && !p.isVisitor) {
            sin(p.timeSec * 6.5f) * 4f + 4f
        } else 0f

        // 6. Orbi / Full-Body Animals / Birds Pack
        canvas.save()
        canvas.translate(drawX, drawY + exJumpY)
        if (p.spinAngleDeg != 0f) {
            canvas.rotate(p.spinAngleDeg)
        } else if (p.sleeping) {
            // Cozy curled tilt while resting on cushion
            canvas.rotate(8f + sin(p.timeSec * 1.45f) * 2.2f)
            canvas.translate(0f, 10f)
        } else {
            val walkBobTilt = sin(p.walkPhase) * 3.8f * p.walkSpeedNorm
            canvas.rotate(p.lookX * 4.0f + p.tiltDeg + walkBobTilt + sipNod + munchNod)
        }

        val scaleBreathX = if (p.sleeping) 1.04f * sleepBreath else 1f
        val scaleBreathY = if (p.sleeping) 0.96f * (1f + (sleepBreath - 1f) * 1.3f) else 1f
        canvas.scale(scale * p.squashX * scaleBreathX, scale * p.squashY * scaleBreathY)

        val lx = p.lookX * 15f
        val ly = p.lookY * 12f
        val isOrbi = p.petType == "orbi"
        val activeBlend = if (isOrbi || isClassic || !p.fullBodyRoam) 0f else p.bodyBlend.coerceIn(0f, 1f)

        // 6a. Full-Body Torso + Animated Legs / Tail (scales smoothly with bodyBlend!)
        if (activeBlend > 0.04f) {
            canvas.save()
            canvas.translate(0f, (1f - activeBlend) * 18f)
            canvas.scale(0.65f + 0.35f * activeBlend, activeBlend)
            drawFullBodyUnderHead(canvas, p, pal)
            canvas.restore()
        } else if (isOrbi && !isClassic && p.orbiLimbsEnabled && p.limbExtend > 0.02f && !p.sleeping) {
            // Cute spring pop-out hands & feet for ORBI (Hybrid & Modern)
            drawOrbiPopOutLimbs(canvas, p, pal)
        } else if (isOrbi && isClassic && p.pointingSide != 0 && !p.sleeping) {
            // Tiny gentle waving hand only when pointing to rain pill in Classic mode
            drawOrbiPopOutLimbs(canvas, p.copy(limbExtend = 0.65f), pal)
        }

        // 6b. Smooth vertical head shift — zero teleport on wake!
        val headOffsetY = -24f * activeBlend
        canvas.save()
        canvas.translate(0f, headOffsetY)

        drawBackHeadFeatures(canvas, p.petType, pal, p.timeSec, p.mood, p.sleeping)
        drawHead3DSphere(canvas, p.petType, pal, p.uiStyle)
        drawFaceMarkings(canvas, p.petType, pal, lx, ly)

        // Rosy cheeks
        fillPaint.color = pal.cheek
        fillPaint.alpha = if (p.mood == "love" || p.gender == "female" || p.sleeping) 152 else 92
        tempRect.set(-60f + lx, 7f + ly, -28f + lx, 25f + ly)
        canvas.drawOval(tempRect, fillPaint)
        tempRect.set(28f + lx, 7f + ly, 60f + lx, 25f + ly)
        canvas.drawOval(tempRect, fillPaint)
        fillPaint.alpha = 255

        drawEyesAndBrows(canvas, p, pal, lx, ly)
        drawMouthAndSnout(canvas, p, pal, lx, ly)
        if (activeBlend < 0.35f && !isClassic) {
            drawFrontPawsOrFeet(canvas, p.petType, pal)
        }

        // Weather props (scarf in winter/snow, umbrella in rain/storm!)
        if (!p.sleeping) {
            if (p.weather == "snow" || p.season == "winter") {
                drawCozyScarf(canvas, p.timeSec)
            }
            val effectiveAcc = if (p.accessory == "auto" && (p.weather == "sunny" && p.season == "summer")) {
                "sunglasses"
            } else p.accessory
            drawAccessory(canvas, effectiveAcc, lx, ly, p.timeSec)

            if (p.weather == "rain" || p.weather == "storm") {
                drawRainUmbrella(canvas, p.timeSec, pal)
            }
        } else {
            drawAccessory(canvas, "nightcap", lx, ly, p.timeSec)
        }

        canvas.restore() // headOffsetY
        canvas.restore() // main transform

        // 7. Foreground routine props (steaming chai cup, food bowl, bouncing ball, exercise sparks!)
        if (!p.isVisitor && !p.sleeping) {
            drawRoutineProp(canvas, p, drawX, drawY, p.radius, beforePet = false)
        }
    }

    private fun drawSleepCushion(canvas: Canvas, cx: Float, cy: Float, scale: Float, t: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        // Soft fluffy cloud pillow lobes
        fillPaint.shader = cushionNightShader
        val bob = sin(t * 1.45f) * 2.5f
        canvas.translate(0f, bob)
        tempRect.set(-124f, -18f, 124f, 38f)
        canvas.drawRoundRect(tempRect, 28f, 28f, fillPaint)
        fillPaint.shader = cloudBedShader
        canvas.drawCircle(-76f, -6f, 28f, fillPaint)
        canvas.drawCircle(76f, -6f, 28f, fillPaint)
        canvas.drawCircle(-32f, -14f, 32f, fillPaint)
        canvas.drawCircle(32f, -14f, 32f, fillPaint)
        fillPaint.shader = null
        strokePaint.color = 0x55FFFFFF
        strokePaint.strokeWidth = 2.5f
        tempRect.set(-116f, -14f, 116f, 34f)
        canvas.drawArc(tempRect, -170f, 160f, false, strokePaint)
        canvas.restore()
    }

    // ---- Signature ORBI Cute Spring Pop-Out Hands & Feet ----
    private fun drawOrbiPopOutLimbs(canvas: Canvas, p: DrawParams, pal: PetPalette) {
        val ext = p.limbExtend.coerceIn(0f, 1f)
        val wave = sin(p.timeSec * 8f) * 14f
        val step = sin(p.walkPhase) * 10f * p.walkSpeedNorm

        // Tiny round feet popping out underneath
        for (side in intArrayOf(-1, 1)) {
            val fx = side * 34f
            val fy = 78f + ext * 34f + (if (side == -1) step else -step)
            fillPaint.color = pal.dark
            tempRect.set(fx - 17f, fy - 12f, fx + 17f, fy + 13f)
            canvas.drawOval(tempRect, fillPaint)
            fillPaint.color = pal.main
            tempRect.set(fx - 14f, fy - 10f, fx + 14f, fy + 8f)
            canvas.drawOval(tempRect, fillPaint)
        }

        // Tiny expressive hands popping out on left/right!
        for (side in intArrayOf(-1, 1)) {
            val isPointing = (p.pointingSide == side)
            val baseX = side * (86f + ext * 26f)
            val baseY = if (isPointing) -10f else (14f + sin(p.timeSec * 5f + side) * 6f * ext)
            canvas.save()
            canvas.translate(baseX, baseY)
            if (isPointing) {
                canvas.rotate(side * -14f)
                // Little pointing arm reaching cleanly toward weather-music pill!
                fillPaint.color = pal.dark
                tempRect.set(-10f, -12f, side * 32f, 12f)
                if (tempRect.left > tempRect.right) {
                    val tmp = tempRect.left; tempRect.left = tempRect.right; tempRect.right = tmp
                }
                canvas.drawRoundRect(tempRect, 12f, 12f, fillPaint)
                fillPaint.color = pal.light
                canvas.drawCircle(side * 28f, 0f, 11f, fillPaint)
            } else {
                canvas.rotate(side * (24f + wave * 0.45f * ext))
                fillPaint.color = pal.dark
                canvas.drawCircle(0f, 0f, 17f, fillPaint)
                fillPaint.color = pal.main
                canvas.drawCircle(-2f, -2f, 13.5f, fillPaint)
                fillPaint.color = pal.light
                canvas.drawCircle(-5f, -5f, 5.5f, fillPaint)
            }
            canvas.restore()
        }
    }

    // ---- Full-Body 3D Torso + Animated Stride Legs + Arms/Wings ----
    private fun drawFullBodyUnderHead(canvas: Canvas, p: DrawParams, pal: PetPalette) {
        val pet = p.petType
        val stride = sin(p.walkPhase) * 18f * p.walkSpeedNorm
        val liftL = max(0f, -cos(p.walkPhase)) * 10f * p.walkSpeedNorm
        val liftR = max(0f, cos(p.walkPhase)) * 10f * p.walkSpeedNorm
        val wag = sin(p.timeSec * (if (p.mood == "happy" || p.mood == "love") 11f else 3.8f)) * 10f

        // Animated tail peeking behind body
        val tailDir = if (p.facing < 0f) 1f else -1f
        if (pet == "dog" || pet == "cat" || pet == "fox") {
            canvas.save()
            canvas.translate(tailDir * 44f, 68f)
            canvas.rotate(tailDir * (28f + wag))
            if (pet == "cat") {
                strokePaint.color = pal.dark
                strokePaint.strokeWidth = 18f
                tempPath.reset()
                tempPath.moveTo(0f, 0f)
                tempPath.cubicTo(tailDir * 36f, -12f, tailDir * 52f, -66f, tailDir * 24f, -86f)
                canvas.drawPath(tempPath, strokePaint)
                strokePaint.color = pal.main
                strokePaint.strokeWidth = 12f
                canvas.drawPath(tempPath, strokePaint)
            } else {
                fillPaint.color = if (pet == "fox") pal.main else pal.dark
                tempPath.reset()
                tempPath.moveTo(0f, -8f)
                tempPath.cubicTo(tailDir * 38f, -38f, tailDir * 66f, -24f, tailDir * 46f, 8f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                if (pet == "fox") {
                    fillPaint.color = 0xFFFFF6EE.toInt()
                    canvas.drawCircle(tailDir * 44f, -14f, 12f, fillPaint)
                }
            }
            canvas.restore()
        } else if (pet == "peacock") {
            // Royal iridescent tail fan behind Peacock!
            val fanOpen = if (p.mood == "happy" || p.mood == "love") 1.15f else 0.92f
            canvas.save()
            canvas.translate(0f, 52f)
            canvas.scale(fanOpen, fanOpen)
            for (ang in floatArrayOf(-68f, -45f, -22f, 0f, 22f, 45f, 68f)) {
                canvas.save()
                canvas.rotate(ang + sin(p.timeSec * 2.2f + ang) * 2.5f)
                fillPaint.color = 0xFF0D9488.toInt()
                tempRect.set(-14f, -148f, 14f, -20f)
                canvas.drawOval(tempRect, fillPaint)
                // Golden-blue peacock feather eye spot
                fillPaint.color = 0xFFFACC15.toInt()
                canvas.drawCircle(0f, -124f, 10f, fillPaint)
                fillPaint.color = 0xFF1D4ED8.toInt()
                canvas.drawCircle(0f, -124f, 6f, fillPaint)
                fillPaint.color = 0xFF38BDF8.toInt()
                canvas.drawCircle(0f, -126f, 2.5f, fillPaint)
                canvas.restore()
            }
            canvas.restore()
        }

        // Back / walking legs
        val isBirdPet = isBird(pet)
        for (side in intArrayOf(-1, 1)) {
            val legX = side * 26f + (if (side == -1) stride else -stride) * 0.65f
            val legY = 92f - (if (side == -1) liftL else liftR)
            if (isBirdPet) {
                fillPaint.color = if (pet == "penguin" || pet == "bird" || pet == "eagle") 0xFFFF9F1C.toInt() else 0xFFD97706.toInt()
                strokePaint.color = fillPaint.color
                strokePaint.strokeWidth = 6f
                canvas.drawLine(side * 20f, 78f, legX, legY + 12f, strokePaint)
                tempRect.set(legX - 16f, legY + 8f, legX + 16f, legY + 22f)
                canvas.drawOval(tempRect, fillPaint)
            } else {
                fillPaint.color = if (pet == "panda") 0xFF1E2430.toInt() else pal.dark
                tempRect.set(legX - 17f, legY - 12f, legX + 17f, legY + 18f)
                canvas.drawRoundRect(tempRect, 14f, 14f, fillPaint)
                // Soft paw pad highlight
                fillPaint.color = if (pet == "panda") 0xFF374151.toInt() else pal.belly
                tempRect.set(legX - 11f, legY + 2f, legX + 11f, legY + 16f)
                canvas.drawOval(tempRect, fillPaint)
            }
        }

        // 3D-shaded plump torso!
        canvas.save()
        canvas.translate(0f, 54f)
        fillPaint.shader = cachedTorsoShader
        val tw = if (pet == "penguin" || pet == "bear" || pet == "panda") 62f else 54f
        val th = if (isBirdPet) 48f else 46f
        tempRect.set(-tw, -th, tw, th)
        canvas.drawOval(tempRect, fillPaint)
        fillPaint.shader = null

        // Soft chest / belly patch
        fillPaint.color = pal.belly
        tempRect.set(-tw * 0.62f, -th * 0.56f, tw * 0.62f, th * 0.72f)
        canvas.drawOval(tempRect, fillPaint)

        // Doggy red collar & shiny golden tag
        if (pet == "dog") {
            strokePaint.color = 0xFFEF4444.toInt()
            strokePaint.strokeWidth = 9f
            tempRect.set(-48f, -54f, 48f, -24f)
            canvas.drawArc(tempRect, 20f, 140f, false, strokePaint)
            fillPaint.color = 0xFFFFD43B.toInt()
            canvas.drawCircle(0f, -26f, 8.5f, fillPaint)
        }
        canvas.restore()

        // Front arms / flapping bird wings!
        for (side in intArrayOf(-1, 1)) {
            val isPointing = (p.pointingSide == side)
            canvas.save()
            val ax = side * (if (isBirdPet) 52f else 48f)
            val ay = 44f
            canvas.translate(ax, ay)

            if (isPointing) {
                canvas.rotate(side * -18f)
                fillPaint.color = pal.dark
                tempRect.set(-9f, -10f, side * 42f, 10f)
                if (tempRect.left > tempRect.right) {
                    val tmp = tempRect.left; tempRect.left = tempRect.right; tempRect.right = tmp
                }
                canvas.drawRoundRect(tempRect, 10f, 10f, fillPaint)
                fillPaint.color = pal.light
                canvas.drawCircle(side * 42f, 0f, 9f, fillPaint)
            } else if (isBirdPet) {
                val flap = sin(p.timeSec * (if (p.mood == "happy") 14f else 5.5f)) * 18f
                canvas.rotate(side * (24f + flap))
                fillPaint.color = if (pet == "parrot") 0xFFEF4444.toInt() else pal.dark
                tempPath.reset()
                tempPath.moveTo(0f, -24f)
                tempPath.cubicTo(side * 34f, -10f, side * 36f, 36f, side * 4f, 44f)
                tempPath.cubicTo(-side * 12f, 28f, -side * 12f, -10f, 0f, -24f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            } else {
                val armSwing = (if (side == -1) -stride else stride) * 0.85f
                canvas.rotate(side * 18f + armSwing)
                fillPaint.color = if (pet == "panda") 0xFF1E2430.toInt() else pal.dark
                tempRect.set(-14f, -10f, 14f, 32f)
                canvas.drawRoundRect(tempRect, 14f, 14f, fillPaint)
                fillPaint.color = pal.belly
                canvas.drawCircle(0f, 24f, 8f, fillPaint)
            }
            canvas.restore()
        }
    }

    // ---- Dedicated Sleek 3D Aquatic Pack (Clownfish, Goldfish, Jellyfish, Dolphin) ----
    private fun drawAquaticCreature(canvas: Canvas, p: DrawParams, pal: PetPalette) {
        val t = p.timeSec
        val lx = p.lookX * 10f
        val ly = p.lookY * 8f

        when (p.petType) {
            "jellyfish" -> {
                // Pulsing translucent jellyfish dome + trailing glowing tentacles!
                val pulse = 1f + sin(t * 3.0f) * 0.08f
                strokePaint.strokeWidth = 6.5f
                for (i in -2..2) {
                    val tx = i * 24f
                    val sway1 = sin(t * 2.8f + i) * 14f
                    val sway2 = cos(t * 2.4f + i * 0.9f) * 20f
                    strokePaint.color = Color.argb(170, Color.red(pal.light), Color.green(pal.light), Color.blue(pal.light))
                    tempPath.reset()
                    tempPath.moveTo(tx, 16f)
                    tempPath.cubicTo(tx + sway1, 56f, tx - sway2, 92f, tx + sway1 * 0.7f, 128f)
                    canvas.drawPath(tempPath, strokePaint)
                }

                canvas.save()
                canvas.scale(pulse, 2f - pulse)
                fillPaint.shader = cachedBodyShader
                tempPath.reset()
                tempPath.moveTo(-92f, 16f)
                tempPath.cubicTo(-96f, -92f, 96f, -92f, 92f, 16f)
                tempPath.cubicTo(54f, 34f, -54f, 34f, -92f, 16f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.shader = null
                // Glowing dome highlight
                fillPaint.color = 0x45FFFFFF
                tempRect.set(-48f, -54f, 6f, -20f)
                canvas.drawOval(tempRect, fillPaint)
                canvas.restore()

                drawSimpleAquaticFace(canvas, lx, ly - 16f, p.sleeping || p.isBlinking, p.mood)
            }

            "dolphin" -> {
                // Sweeping tail fluke
                val fluke = sin(t * 4.2f) * 10f
                fillPaint.color = pal.dark
                tempPath.reset()
                tempPath.moveTo(-78f, 10f)
                tempPath.lineTo(-132f, -24f + fluke)
                tempPath.lineTo(-116f, 12f + fluke * 0.5f)
                tempPath.lineTo(-130f, 44f + fluke)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)

                // Dorsal fin
                tempPath.reset()
                tempPath.moveTo(-16f, -54f)
                tempPath.quadTo(-40f, -108f, 18f, -64f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)

                // Sleek 3D curved dolphin body
                fillPaint.shader = cachedBodyShader
                tempPath.reset()
                tempPath.moveTo(-88f, 6f)
                tempPath.cubicTo(-58f, -72f, 58f, -72f, 92f, 0f)
                tempPath.cubicTo(118f, 10f, 126f, 24f, 92f, 28f)
                tempPath.cubicTo(48f, 62f, -48f, 58f, -88f, 6f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.shader = null

                // Cream belly curve
                fillPaint.color = pal.belly
                tempPath.reset()
                tempPath.moveTo(-64f, 18f)
                tempPath.cubicTo(-10f, 50f, 54f, 48f, 88f, 22f)
                tempPath.cubicTo(40f, 28f, -18f, 26f, -64f, 18f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)

                // Flipper
                fillPaint.color = pal.dark
                tempRect.set(-14f, 28f, 34f, 56f)
                canvas.drawOval(tempRect, fillPaint)

                // Cute gloss + dolphin eye & smile
                fillPaint.color = 0x45FFFFFF
                tempRect.set(-34f, -46f, 36f, -26f)
                canvas.drawOval(tempRect, fillPaint)
                drawSimpleAquaticFace(canvas, 44f + lx * 0.4f, 0f + ly * 0.4f, p.sleeping || p.isBlinking, p.mood)
            }

            else -> { // Clownfish & Goldfish
                val isGold = p.petType == "goldfish"
                val wag = sin(t * (if (isGold) 5.5f else 7.2f)) * 12f
                // Flowing tail fin
                fillPaint.color = if (isGold) 0x99FFE082.toInt() else pal.dark
                tempPath.reset()
                tempPath.moveTo(-70f, 0f)
                tempPath.cubicTo(-110f, -46f + wag, -142f, -38f + wag, -126f, 0f)
                tempPath.cubicTo(-142f, 42f + wag, -110f, 48f + wag, -70f, 0f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)

                // Dorsal fin
                fillPaint.color = pal.dark
                tempPath.reset()
                tempPath.moveTo(-36f, -52f)
                tempPath.quadTo(-4f, -94f, 34f, -50f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)

                // Plump 3D fish body
                fillPaint.shader = cachedBodyShader
                tempRect.set(-84f, -60f, 92f, 60f)
                canvas.drawOval(tempRect, fillPaint)
                fillPaint.shader = null

                // Iconic white stripes for Clownfish!
                if (!isGold) {
                    fillPaint.color = Color.WHITE
                    tempRect.set(-14f, -58f, 16f, 58f)
                    canvas.drawRoundRect(tempRect, 12f, 12f, fillPaint)
                    tempRect.set(34f, -48f, 52f, 48f)
                    canvas.drawRoundRect(tempRect, 9f, 9f, fillPaint)
                    strokePaint.color = 0xFF1E1B18.toInt()
                    strokePaint.strokeWidth = 3f
                    canvas.drawRoundRect(RectF(-14f, -58f, 16f, 58f), 12f, 12f, strokePaint)
                }

                // Side pectoral fin
                canvas.save()
                canvas.translate(8f, 18f)
                canvas.rotate(sin(t * 6f) * 14f)
                fillPaint.color = pal.light
                tempRect.set(-22f, -8f, 12f, 22f)
                canvas.drawOval(tempRect, fillPaint)
                canvas.restore()

                // Glossy top highlight
                fillPaint.color = 0x45FFFFFF
                tempRect.set(-40f, -46f, 32f, -26f)
                canvas.drawOval(tempRect, fillPaint)

                drawSimpleAquaticFace(canvas, 50f + lx * 0.35f, -4f + ly * 0.35f, p.sleeping || p.isBlinking, p.mood)
            }
        }
    }

    private fun drawSimpleAquaticFace(canvas: Canvas, x: Float, y: Float, closed: Boolean, mood: String) {
        if (closed) {
            strokePaint.color = 0xFF181A20.toInt()
            strokePaint.strokeWidth = 4f
            tempRect.set(x - 10f, y - 6f, x + 10f, y + 10f)
            canvas.drawArc(tempRect, 20f, 140f, false, strokePaint)
            return
        }
        fillPaint.color = Color.WHITE
        canvas.drawCircle(x, y, 16f, fillPaint)
        fillPaint.color = 0xFF141824.toInt()
        canvas.drawCircle(x + 2f, y, 10.5f, fillPaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(x - 2f, y - 4f, 4f, fillPaint)

        strokePaint.color = 0xFF26211E.toInt()
        strokePaint.strokeWidth = 3.5f
        val my = y + 20f
        if (mood == "happy" || mood == "love") {
            tempRect.set(x - 8f, my - 8f, x + 16f, my + 12f)
            canvas.drawArc(tempRect, 10f, 150f, false, strokePaint)
        } else {
            tempRect.set(x - 6f, my - 6f, x + 12f, my + 8f)
            canvas.drawArc(tempRect, 20f, 140f, false, strokePaint)
        }
    }

    // ---- Head Back Features (Ears, Crests, Alien Antennae) ----
    private fun drawBackHeadFeatures(
        canvas: Canvas,
        pet: String,
        pal: PetPalette,
        t: Float,
        mood: String,
        sleeping: Boolean
    ) {
        val wiggle = if (sleeping) 0f else sin(t * (if (mood == "happy" || mood == "love") 10f else 3.5f)) * 7f
        when (pet) {
            "dog" -> {
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 86f, -26f)
                    canvas.rotate(side * (16f + wiggle * 0.4f))
                    fillPaint.color = pal.dark
                    tempPath.reset()
                    tempPath.moveTo(-side * 16f, -16f)
                    tempPath.cubicTo(side * 22f, -30f, side * 38f, 24f, side * 14f, 66f)
                    tempPath.cubicTo(0f, 82f, -side * 24f, 52f, -side * 14f, 10f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                    canvas.restore()
                }
            }
            "cat" -> {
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
                for (side in intArrayOf(-1, 1)) {
                    canvas.save()
                    canvas.translate(side * 34f, -80f)
                    canvas.rotate(if (side == 1) 18f + wiggle * 0.45f else -7f - wiggle * 0.3f)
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
            "frog" -> {
                fillPaint.color = pal.main
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawCircle(side * 46f, -72f, 30f, fillPaint)
                }
            }
            "owl" -> {
                // Signature tufted Owl ear plumes!
                for (side in intArrayOf(-1, 1)) {
                    fillPaint.color = pal.dark
                    tempPath.reset()
                    tempPath.moveTo(side * 42f, -72f)
                    tempPath.lineTo(side * 76f, -112f)
                    tempPath.lineTo(side * 78f, -60f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                }
            }
            "bird" -> {
                for (ang in floatArrayOf(-24f, -6f, 14f)) {
                    canvas.save()
                    canvas.translate(0f, -94f)
                    canvas.rotate(ang + sin(t * 3.8f) * 4f)
                    fillPaint.color = pal.dark
                    tempRect.set(-8f, -26f, 8f, 10f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "parrot" -> {
                // Vibrant tropical Scarlet-Gold crest!
                val cols = intArrayOf(0xFFEF4444.toInt(), 0xFFFACC15.toInt(), 0xFF38BDF8.toInt())
                val angs = floatArrayOf(-28f, -6f, 16f)
                for (i in 0..2) {
                    canvas.save()
                    canvas.translate(0f, -94f)
                    canvas.rotate(angs[i] + sin(t * 4f + i) * 3f)
                    fillPaint.color = cols[i]
                    tempRect.set(-8f, -34f, 8f, 10f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "peacock" -> {
                // Delicate golden royal peacock aigrette crown!
                strokePaint.color = 0xFF0C4A6E.toInt()
                strokePaint.strokeWidth = 3f
                for (ang in floatArrayOf(-22f, 0f, 22f)) {
                    canvas.save()
                    canvas.translate(0f, -92f)
                    canvas.rotate(ang)
                    canvas.drawLine(0f, 0f, 0f, -36f, strokePaint)
                    fillPaint.color = 0xFF22D3EE.toInt()
                    canvas.drawCircle(0f, -38f, 6.5f, fillPaint)
                    canvas.restore()
                }
            }
            "eagle" -> {
                // Fierce swept white head crown feathers
                fillPaint.color = 0xFFF8FAFC.toInt()
                for (ang in floatArrayOf(-30f, 0f, 30f)) {
                    canvas.save()
                    canvas.translate(0f, -90f)
                    canvas.rotate(ang)
                    tempRect.set(-14f, -20f, 14f, 12f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                }
            }
            "alien" -> {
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

                    canvas.save()
                    canvas.translate(tipX, tipY)
                    val hs = 0.85f + pulse * 0.45f
                    canvas.scale(hs, hs)
                    fillPaint.shader = cachedAlienHaloShader
                    canvas.drawCircle(0f, 0f, 36f, fillPaint)
                    fillPaint.shader = null
                    canvas.restore()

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

    // ---- True 3D Multi-Layer Sphere Head Shading ----
    private fun drawHead3DSphere(canvas: Canvas, pet: String, pal: PetPalette, uiStyle: String) {
        fillPaint.shader = cachedBodyShader
        // Classic v4.2.0 uses the iconic adorable smooth round kawaii sphere for EVERY pet!
        // Hybrid uses soft sculpted plush silhouettes + glossy oval sheen!
        // Modern uses crisp sculpted silhouettes + bold Fresnel rim light (no forehead gloss oval)!
        val eff = if (uiStyle == "classic") "orbi" else pet
        when (eff) {
            "dog" -> {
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
                tempRect.set(-112f, -80f, 112f, 96f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "penguin" -> {
                tempRect.set(-90f, -102f, 90f, 100f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "bird", "parrot", "peacock" -> {
                tempPath.reset()
                tempPath.moveTo(0f, -96f)
                tempPath.cubicTo(58f, -96f, 90f, -42f, 94f, 16f)
                tempPath.cubicTo(98f, 70f, 58f, 98f, 0f, 98f)
                tempPath.cubicTo(-58f, 98f, -98f, 70f, -94f, 16f)
                tempPath.cubicTo(-90f, -42f, -58f, -96f, 0f, -96f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "eagle" -> {
                // Snowy bald eagle head contrast!
                canvas.drawCircle(0f, 0f, 96f, fillPaint)
                fillPaint.shader = null
                fillPaint.color = 0xFFF8FAFC.toInt()
                tempPath.reset()
                tempPath.moveTo(-92f, 26f)
                tempPath.cubicTo(-102f, -64f, -64f, -98f, 0f, -98f)
                tempPath.cubicTo(64f, -98f, 102f, -64f, 92f, 26f)
                tempPath.lineTo(66f, 14f)
                tempPath.lineTo(36f, 34f)
                tempPath.lineTo(0f, 14f)
                tempPath.lineTo(-36f, 34f)
                tempPath.lineTo(-66f, 14f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            "alien" -> {
                tempPath.reset()
                tempPath.moveTo(0f, -100f)
                tempPath.cubicTo(78f, -100f, 104f, -40f, 94f, 24f)
                tempPath.cubicTo(82f, 78f, 38f, 108f, 0f, 108f)
                tempPath.cubicTo(-38f, 108f, -82f, 78f, -94f, 24f)
                tempPath.cubicTo(-104f, -40f, -78f, -100f, 0f, -100f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
            }
            else -> canvas.drawCircle(0f, 0f, 100f, fillPaint)
        }
        fillPaint.shader = null

        if (uiStyle == "classic") {
            // Iconic v4.2.0 clean white upper arc rim + luminous soft jelly-gloss highlight
            strokePaint.color = 0x46FFFFFF
            strokePaint.strokeWidth = 2.8f
            tempRect.set(-98f, -98f, 98f, 98f)
            canvas.drawArc(tempRect, -153f, 126f, false, strokePaint)

            canvas.save()
            canvas.translate(-34f, -54f)
            canvas.rotate(-28f)
            fillPaint.color = 0x68FFFFFF
            tempRect.set(-30f, -13f, 30f, 13f)
            canvas.drawOval(tempRect, fillPaint)
            fillPaint.color = 0x48FFFFFF
            canvas.drawCircle(36f, 10f, 7f, fillPaint)
            canvas.restore()
        } else if (uiStyle == "modern") {
            // Crisp Modern 3D rim light + subtle dark contour outline (matte sculpted vinyl feel!)
            strokePaint.color = Color.argb(115, Color.red(pal.light), Color.green(pal.light), Color.blue(pal.light))
            strokePaint.strokeWidth = 7.5f
            tempRect.set(-93f, -93f, 93f, 93f)
            canvas.drawArc(tempRect, 18f, 124f, false, strokePaint)

            strokePaint.color = Color.argb(80, Color.red(pal.dark), Color.green(pal.dark), Color.blue(pal.dark))
            strokePaint.strokeWidth = 3.2f
            canvas.drawCircle(0f, 0f, 99f, strokePaint)

            strokePaint.color = 0x70FFFFFF
            strokePaint.strokeWidth = 3.0f
            tempRect.set(-91f, -91f, 91f, 91f)
            canvas.drawArc(tempRect, -150f, 88f, false, strokePaint)
        } else {
            // Hybrid Mix: plush 3D rim bounce + gentle v4.2.0 glossy sheen!
            strokePaint.color = Color.argb(66, Color.red(pal.light), Color.green(pal.light), Color.blue(pal.light))
            strokePaint.strokeWidth = 5.5f
            tempRect.set(-92f, -92f, 92f, 92f)
            canvas.drawArc(tempRect, 20f, 115f, false, strokePaint)

            strokePaint.color = 0x56FFFFFF
            strokePaint.strokeWidth = 3.0f
            tempRect.set(-90f, -90f, 90f, 90f)
            canvas.drawArc(tempRect, -158f, 110f, false, strokePaint)

            canvas.save()
            canvas.translate(-35f, -52f)
            canvas.rotate(-28f)
            fillPaint.color = 0x42FFFFFF
            tempRect.set(-25f, -11.5f, 25f, 11.5f)
            canvas.drawOval(tempRect, fillPaint)
            fillPaint.color = 0x30FFFFFF
            canvas.drawCircle(32f, 8f, 5.5f, fillPaint)
            canvas.restore()
        }

        // Signature Orbi floating soft halo crown ring (Hybrid & Modern)
        if (pet == "orbi" && uiStyle != "classic") {
            strokePaint.color = 0x44FFFFFF
            strokePaint.strokeWidth = 2.6f
            tempRect.set(-64f, -118f, 64f, -98f)
            canvas.drawOval(tempRect, strokePaint)
        }
    }

    private fun drawFaceMarkings(canvas: Canvas, pet: String, pal: PetPalette, lx: Float, ly: Float) {
        when (pet) {
            "cat" -> {
                strokePaint.color = pal.dark
                strokePaint.alpha = 115
                strokePaint.strokeWidth = 6f
                canvas.drawLine(lx * 0.4f, -78f, lx * 0.4f, -54f, strokePaint)
                canvas.drawLine(-20f + lx * 0.4f, -74f, -15f + lx * 0.4f, -56f, strokePaint)
                canvas.drawLine(20f + lx * 0.4f, -74f, 15f + lx * 0.4f, -56f, strokePaint)
                strokePaint.alpha = 255
            }
            "dog", "bear" -> {
                fillPaint.color = pal.belly
                tempRect.set(lx - 42f, ly + 2f, lx + 42f, ly + 58f)
                canvas.drawOval(tempRect, fillPaint)
            }
            "fox" -> {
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
            "owl" -> {
                fillPaint.color = pal.belly
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawCircle(side * 31f + lx, -6f + ly, 34f, fillPaint)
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
            "bird", "parrot" -> {
                fillPaint.color = pal.belly
                tempRect.set(lx - 52f, ly + 12f, lx + 52f, ly + 82f)
                canvas.drawOval(tempRect, fillPaint)
            }
        }
    }

    private fun drawEyesAndBrows(canvas: Canvas, p: DrawParams, pal: PetPalette, lx: Float, ly: Float) {
        val pet = p.petType
        val eyeSpacing = if (pet == "frog") 44f else if (pet == "alien") 38f else 33f
        val eyeY = (if (pet == "frog") -68f else -8f) + ly
        val eyeR = when {
            pet == "alien" || pet == "owl" -> 21f
            p.vibe == "cute" -> 17.5f
            p.vibe == "mature" -> 14.5f
            else -> 16.5f
        }

        for (side in intArrayOf(-1, 1)) {
            val ex = side * eyeSpacing + lx
            if (pet == "dog") {
                fillPaint.color = pal.dark
                tempRect.set(ex - 9f, eyeY - eyeR * 1.65f - 4f, ex + 9f, eyeY - eyeR * 1.65f + 4f)
                canvas.drawOval(tempRect, fillPaint)
            } else if (pet == "eagle") {
                strokePaint.color = 0xFF1E2430.toInt()
                strokePaint.strokeWidth = 6f
                canvas.drawLine(ex - side * 14f, eyeY - 12f, ex + side * 12f, eyeY - 22f, strokePaint)
            } else if (pet != "alien") {
                strokePaint.color = 0xFF2A1E17.toInt()
                strokePaint.strokeWidth = if (p.gender == "male") 5f else 3.2f
                val browY = eyeY - eyeR * 1.38f
                if (p.vibe == "mature") {
                    canvas.drawLine(ex - 12f, browY, ex + 12f, browY, strokePaint)
                } else {
                    tempPath.reset()
                    tempPath.moveTo(ex - 11f, browY + 3f)
                    tempPath.quadTo(ex, browY - 5f, ex + 11f, browY + 3f)
                    canvas.drawPath(tempPath, strokePaint)
                }
            }

            if (p.sleeping || p.isBlinking) {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = 4f
                val arcR = eyeR * 0.72f
                tempRect.set(ex - arcR, eyeY - arcR, ex + arcR, eyeY + arcR)
                canvas.drawArc(tempRect, 27f, 126f, false, strokePaint)
                continue
            }
            if (p.lightningFlash > 0.55f) {
                // Startled wide eyes on thunder!
                fillPaint.color = Color.WHITE
                canvas.drawCircle(ex, eyeY, eyeR * 1.12f, fillPaint)
                fillPaint.color = 0xFF141824.toInt()
                canvas.drawCircle(ex, eyeY, eyeR * 0.38f, fillPaint)
                continue
            }
            if (p.mood == "happy" || (p.mood == "wink" && side == 1)) {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = 4.6f
                val arcR = eyeR * 0.76f
                val cyArc = eyeY + eyeR * 0.25f
                tempRect.set(ex - arcR, cyArc - arcR, ex + arcR, cyArc + arcR)
                canvas.drawArc(tempRect, 207f, 126f, false, strokePaint)
                continue
            }
            if (p.mood == "love") {
                drawHeart(canvas, ex, eyeY, eyeR * 0.98f, 0xFFFF3B6B.toInt())
                continue
            }

            if (pet == "alien") {
                canvas.save()
                canvas.translate(ex, eyeY)
                canvas.rotate(side * -22f)
                fillPaint.color = 0xFF0F172A.toInt()
                tempRect.set(-eyeR * 0.85f, -eyeR * 1.15f, eyeR * 0.85f, eyeR * 1.15f)
                canvas.drawOval(tempRect, fillPaint)
                fillPaint.color = pal.light
                canvas.drawCircle(p.lookX * 4f - 3f, p.lookY * 4f - 6f, 6.2f, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(p.lookX * 4f - 4f, p.lookY * 4f - 8f, 3.2f, fillPaint)
                canvas.restore()
                continue
            }

            fillPaint.color = if (pet == "owl") 0xFFFFD166.toInt() else Color.WHITE
            canvas.drawCircle(ex, eyeY, eyeR, fillPaint)
            val pupilShiftX = p.lookX * eyeR * 0.30f + (if (p.vibe == "funny") side * 3f else 0f)
            val pupilShiftY = p.lookY * eyeR * 0.30f
            fillPaint.color = 0xFF181A20.toInt()
            canvas.drawCircle(ex + pupilShiftX, eyeY + pupilShiftY, eyeR * 0.65f, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawCircle(ex + pupilShiftX - eyeR * 0.22f, eyeY + pupilShiftY - eyeR * 0.24f, eyeR * 0.25f, fillPaint)
            canvas.drawCircle(ex + pupilShiftX + eyeR * 0.20f, eyeY + pupilShiftY + eyeR * 0.19f, eyeR * 0.11f, fillPaint)

            if (p.gender == "female") {
                strokePaint.color = 0xFF1E1B18.toInt()
                strokePaint.strokeWidth = 2.8f
                canvas.drawLine(ex + side * eyeR * 0.85f, eyeY - eyeR * 0.35f, ex + side * eyeR * 1.28f, eyeY - eyeR * 0.64f, strokePaint)
            }
        }
    }

    private fun drawMouthAndSnout(canvas: Canvas, p: DrawParams, pal: PetPalette, lx: Float, ly: Float) {
        val pet = p.petType
        val mx = lx
        val my = 22f + ly

        if (isBird(pet)) {
            val openGap = if (p.mood == "happy" || p.mood == "surprised") 5f else 0f
            fillPaint.color = if (pet == "parrot" || pet == "eagle") 0xFFFACC15.toInt() else 0xFFFF9F1C.toInt()
            tempPath.reset()
            tempPath.moveTo(mx - 14f, my - 5f)
            tempPath.lineTo(mx, my - 15f)
            tempPath.lineTo(mx + 14f, my - 5f)
            tempPath.close()
            canvas.drawPath(tempPath, fillPaint)
            fillPaint.color = 0xFFEA7C0B.toInt()
            tempPath.reset()
            if (pet == "parrot" || pet == "eagle") {
                // Curved hooked beak
                tempPath.moveTo(mx - 12f, my - 3f + openGap)
                tempPath.quadTo(mx, my + 24f + openGap, mx + 12f, my - 3f + openGap)
            } else {
                tempPath.moveTo(mx - 11f, my - 2f + openGap)
                tempPath.lineTo(mx, my + 14f + openGap)
                tempPath.lineTo(mx + 11f, my - 2f + openGap)
            }
            tempPath.close()
            canvas.drawPath(tempPath, fillPaint)
            return
        }

        when (pet) {
            "dog" -> {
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
                strokePaint.strokeWidth = 3.6f
                if (p.sleeping) {
                    canvas.drawCircle(mx, my + 16f, 6.5f, strokePaint)
                } else {
                    tempRect.set(mx - 20f, my + 2f, mx, my + 22f)
                    canvas.drawArc(tempRect, 15f, 150f, false, strokePaint)
                    tempRect.set(mx, my + 2f, mx + 20f, my + 22f)
                    canvas.drawArc(tempRect, 15f, 150f, false, strokePaint)
                    fillPaint.color = 0xFFFF6B8B.toInt()
                    tempRect.set(mx - 9f, my + 14f, mx + 9f, my + 32f)
                    canvas.drawRoundRect(tempRect, 9f, 9f, fillPaint)
                }
                return
            }
            "cat" -> {
                strokePaint.color = 0xAA26211E.toInt()
                strokePaint.strokeWidth = 2.6f
                for (side in intArrayOf(-1, 1)) {
                    canvas.drawLine(side * 56f + lx, ly + 8f, side * 116f + lx, ly - 4f, strokePaint)
                    canvas.drawLine(side * 58f + lx, ly + 17f, side * 120f + lx, ly + 18f, strokePaint)
                    canvas.drawLine(side * 54f + lx, ly + 26f, side * 112f + lx, ly + 36f, strokePaint)
                }
                fillPaint.color = 0xFFFF758F.toInt()
                tempPath.reset()
                tempPath.moveTo(mx - 8f, my - 10f)
                tempPath.lineTo(mx + 8f, my - 10f)
                tempPath.lineTo(mx, my - 2f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                strokePaint.color = 0xFF26211E.toInt()
                strokePaint.strokeWidth = 3.5f
                if (p.sleeping) {
                    canvas.drawCircle(mx, my + 8f, 6f, strokePaint)
                } else {
                    tempRect.set(mx - 15f, my - 6f, mx, my + 10f)
                    canvas.drawArc(tempRect, 15f, 155f, false, strokePaint)
                    tempRect.set(mx, my - 6f, mx + 15f, my + 10f)
                    canvas.drawArc(tempRect, 10f, 155f, false, strokePaint)
                }
                return
            }
            "fox", "bear", "panda", "bunny" -> {
                fillPaint.color = if (pet == "bunny") 0xFFFF8FA3.toInt() else 0xFF26211E.toInt()
                tempRect.set(mx - 10f, my - 12f, mx + 10f, my)
                canvas.drawOval(tempRect, fillPaint)
            }
        }

        strokePaint.color = 0xFF26211E.toInt()
        strokePaint.strokeWidth = 3.6f
        when {
            p.sleeping -> canvas.drawCircle(mx, my + 6f, 6.5f, strokePaint)
            p.mood == "surprised" || p.lightningFlash > 0.55f -> {
                fillPaint.color = 0xFFD64550.toInt()
                tempRect.set(mx - 9f, my - 4f, mx + 9f, my + 18f)
                canvas.drawOval(tempRect, fillPaint)
            }
            p.mood == "happy" || p.mood == "love" -> {
                fillPaint.color = 0xFFE04F5F.toInt()
                tempRect.set(mx - 17f, my - 13f, mx + 17f, my + 19f)
                canvas.drawArc(tempRect, 9f, 162f, true, fillPaint)
            }
            else -> {
                val mw = if (pet == "frog") 28f else 14f
                tempRect.set(mx - mw, my - 10f, mx + mw, my + 16f)
                canvas.drawArc(tempRect, 22f, 136f, false, strokePaint)
            }
        }
    }

    private fun drawFrontPawsOrFeet(canvas: Canvas, pet: String, pal: PetPalette) {
        if (pet == "cat" || pet == "dog") {
            fillPaint.color = pal.belly
            for (side in intArrayOf(-1, 1)) {
                tempRect.set(side * 36f - 14f, 84f, side * 36f + 14f, 102f)
                canvas.drawOval(tempRect, fillPaint)
            }
        } else if (isBird(pet)) {
            fillPaint.color = 0xFFFF9F1C.toInt()
            for (side in intArrayOf(-1, 1)) {
                tempRect.set(side * 26f - 13f, 88f, side * 26f + 13f, 104f)
                canvas.drawOval(tempRect, fillPaint)
            }
        }
    }

    private fun drawCozyScarf(canvas: Canvas, t: Float) {
        // Warm red knitted scarf with fluttering tail in Winter / Snow!
        fillPaint.color = 0xFFE11D48.toInt()
        tempRect.set(-76f, 70f, 76f, 100f)
        canvas.drawRoundRect(tempRect, 15f, 15f, fillPaint)
        strokePaint.color = 0xFFFFE4E6.toInt()
        strokePaint.strokeWidth = 3f
        canvas.drawLine(-48f, 72f, -48f, 98f, strokePaint)
        canvas.drawLine(-24f, 72f, -24f, 98f, strokePaint)
        canvas.drawLine(0f, 72f, 0f, 98f, strokePaint)
        canvas.drawLine(24f, 72f, 24f, 98f, strokePaint)
        canvas.drawLine(48f, 72f, 48f, 98f, strokePaint)
        // Fluttering tail
        val flutter = sin(t * 4f) * 8f
        canvas.save()
        canvas.translate(42f, 92f)
        canvas.rotate(-12f + flutter)
        tempRect.set(-12f, 0f, 14f, 46f)
        canvas.drawRoundRect(tempRect, 8f, 8f, fillPaint)
        canvas.restore()
    }

    private fun drawRainUmbrella(canvas: Canvas, t: Float, pal: PetPalette) {
        canvas.save()
        canvas.translate(18f, -118f + sin(t * 3f) * 3f)
        canvas.rotate(-8f)
        // Handle
        strokePaint.color = 0xFF78350F.toInt()
        strokePaint.strokeWidth = 6f
        canvas.drawLine(0f, -16f, 0f, 68f, strokePaint)
        // Canopy
        fillPaint.color = 0xFF38BDF8.toInt()
        tempRect.set(-86f, -60f, 86f, 22f)
        canvas.drawArc(tempRect, 180f, 180f, true, fillPaint)
        // Center vibrant stripe
        fillPaint.color = pal.main
        tempRect.set(-34f, -60f, 34f, 22f)
        canvas.drawArc(tempRect, 180f, 180f, true, fillPaint)
        fillPaint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(0f, -62f, 6f, fillPaint)
        canvas.restore()
    }

    private fun drawAccessory(canvas: Canvas, acc: String, lx: Float, ly: Float, t: Float) {
        if (acc == "none" || acc == "auto") return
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

    private val routineTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private fun drawRoutineProp(canvas: Canvas, p: DrawParams, cx: Float, cy: Float, r: Float, beforePet: Boolean) {
        val t = p.timeSec
        val side = if (p.propSide != 0) p.propSide.toFloat() else if (p.facing >= 0f) 1f else -1f
        val fish = isFish(p.petType)
        fillPaint.shader = null
        strokePaint.shader = null
        when (p.routineKey) {
            "chai_morning", "chai_evening" -> {
                if (beforePet) return
                val s = sin(t * 1.4f)
                val lift = if (s > 0.65f) (s - 0.65f) * r * 0.85f else 0f
                val tx = cx + side * r * 1.18f
                val ty = cy + r * 0.44f - lift
                fillPaint.color = 0xFFFFF8E7.toInt()
                tempRect.set(tx - r * 0.34f, ty + r * 0.14f, tx + r * 0.34f, ty + r * 0.28f)
                canvas.drawOval(tempRect, fillPaint)
                fillPaint.color = if (p.routineKey == "chai_morning") 0xFFC26A3E.toInt() else 0xFFFDE68A.toInt()
                tempPath.reset()
                tempPath.moveTo(tx - r * 0.22f, ty - r * 0.18f)
                tempPath.lineTo(tx + r * 0.22f, ty - r * 0.18f)
                tempPath.lineTo(tx + r * 0.16f, ty + r * 0.19f)
                tempPath.lineTo(tx - r * 0.16f, ty + r * 0.19f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.color = 0xFF9C5221.toInt()
                tempRect.set(tx - r * 0.20f, ty - r * 0.23f, tx + r * 0.20f, ty - r * 0.12f)
                canvas.drawOval(tempRect, fillPaint)
                strokePaint.color = 0xAAFFFFFF.toInt()
                strokePaint.strokeWidth = max(2f, r * 0.036f)
                for (k in -1..1) {
                    val sy = ty - r * 0.28f - ((t * 0.9f + k * 0.33f) % 1f) * r * 0.48f
                    val sx = tx + k * r * 0.09f + sin(t * 3.5f + k) * r * 0.06f
                    canvas.drawLine(sx, sy, sx + sin(t * 4f) * r * 0.05f, sy - r * 0.14f, strokePaint)
                }
            }
            "lunch" -> {
                if (beforePet) return
                val bx = cx + side * r * 1.15f
                val by = cy + r * 0.68f
                fillPaint.color = if (fish) 0xFF67E8F9.toInt() else 0xFFEF4444.toInt()
                tempPath.reset()
                tempPath.moveTo(bx - r * 0.38f, by)
                tempPath.lineTo(bx + r * 0.38f, by)
                tempPath.lineTo(bx + r * 0.28f, by + r * 0.26f)
                tempPath.lineTo(bx - r * 0.28f, by + r * 0.26f)
                tempPath.close()
                canvas.drawPath(tempPath, fillPaint)
                fillPaint.color = 0xFFFFD166.toInt()
                for (i in -2..2) {
                    canvas.drawCircle(bx + i * r * 0.10f, by - r * 0.04f - abs(i % 2) * r * 0.05f, r * 0.09f, fillPaint)
                }
            }
            "play" -> {
                if (beforePet) return
                val bounce = abs(sin(t * 4.2f))
                val bx = cx + side * (r * 1.28f + sin(t * 2.1f) * r * 0.28f)
                val by = cy + r * 0.72f - bounce * r * 0.90f
                fillPaint.color = 0xFFEF4444.toInt()
                canvas.drawCircle(bx, by, r * 0.24f, fillPaint)
                fillPaint.color = 0xFFFDE047.toInt()
                tempRect.set(bx - r * 0.24f, by - r * 0.08f, bx + r * 0.24f, by + r * 0.08f)
                canvas.drawOval(tempRect, fillPaint)
                fillPaint.color = 0xAAFFFFFF.toInt()
                canvas.drawCircle(bx - r * 0.08f, by - r * 0.09f, r * 0.06f, fillPaint)
            }
            "exercise" -> {
                if (beforePet) return
                val dropY = -r * 0.45f + ((t * 1.5f) % 1f) * r * 0.35f
                fillPaint.color = 0xCC38BDF8.toInt()
                canvas.drawCircle(cx + side * r * 0.90f, cy + dropY, r * 0.08f, fillPaint)
                routineTextPaint.textSize = r * 0.34f
                routineTextPaint.color = 0xFFFFD43B.toInt()
                canvas.drawText("⚡", cx - side * r * 0.98f, cy - r * 0.65f + sin(t * 6f) * r * 0.06f, routineTextPaint)
            }
            "garden_walk", "stroll" -> {
                if (!beforePet || fish) return
                val fx = cx + side * r * 1.24f + sin(t * 1.6f) * r * 0.38f
                val fy = cy - r * 0.80f + cos(t * 2.8f) * r * 0.22f
                if (p.routineKey == "stroll") {
                    fillPaint.color = 0x55FDE047
                    canvas.drawCircle(fx, fy, r * 0.16f, fillPaint)
                    fillPaint.color = 0xFFFFF3A8.toInt()
                    canvas.drawCircle(fx, fy, r * 0.06f, fillPaint)
                } else {
                    val wing = abs(sin(t * 12f)) * r * 0.14f + r * 0.04f
                    fillPaint.color = 0xFFFF99C8.toInt()
                    tempRect.set(fx - wing, fy - r * 0.09f, fx, fy + r * 0.09f)
                    canvas.drawOval(tempRect, fillPaint)
                    fillPaint.color = 0xFFFDE047.toInt()
                    tempRect.set(fx, fy - r * 0.09f, fx + wing, fy + r * 0.09f)
                    canvas.drawOval(tempRect, fillPaint)
                }
            }
        }
        fillPaint.alpha = 255
        strokePaint.alpha = 255
    }

    /** Floating cute speech/emote bubble used during friend meetups! */
    fun drawMeetupBubble(canvas: Canvas, x: Float, y: Float, emote: String, size: Float, alpha: Float) {
        if (alpha <= 0.02f) return
        val a = (alpha.coerceIn(0f, 1f) * 245f).toInt()
        fillPaint.shader = null
        strokePaint.shader = null
        fillPaint.color = Color.argb(a, 255, 253, 245)
        tempRect.set(x - size * 0.72f, y - size * 0.56f, x + size * 0.72f, y + size * 0.52f)
        canvas.drawRoundRect(tempRect, size * 0.46f, size * 0.46f, fillPaint)
        strokePaint.color = Color.argb((alpha * 220f).toInt(), 255, 212, 59)
        strokePaint.strokeWidth = max(2f, size * 0.06f)
        canvas.drawRoundRect(tempRect, size * 0.46f, size * 0.46f, strokePaint)
        routineTextPaint.color = Color.argb(a, 20, 20, 35)
        routineTextPaint.textSize = size * 0.58f
        canvas.drawText(emote, x, y + size * 0.20f, routineTextPaint)
        fillPaint.alpha = 255
        strokePaint.alpha = 255
    }
}
