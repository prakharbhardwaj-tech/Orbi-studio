package com.orbi.pet

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * Seated iconographic deity art, drawn once into a cached bitmap (never per frame).
 * Local space: x = 0 is centre, y = 0 is the bottom of the seat, negative is up.
 * Art fits inside x [-500, 500], y [-1100, 40].
 */
class OrbiDeityArt {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    private val gold = 0xFFF2C14E.toInt()
    private val goldDark = 0xFFB97F1E.toInt()
    private val goldLight = 0xFFFFE9A6.toInt()
    private val ink = 0xFF3A2218.toInt()
    private val red = 0xFFC62833.toInt()
    private val white = 0xFFFDFBF4.toInt()
    private val green = 0xFF2F8F5B.toInt()

    private class Style(
        val skin: Int,
        val shade: Int,
        val cloth: Int,
        val clothDark: Int,
        val sash: Int
    )

    private fun styleOf(id: String): Style = when (id) {
        "ganesh" -> Style(0xFFF2A07B.toInt(), 0xFFD27A58.toInt(), 0xFFF6C128.toInt(), 0xFFC98A10.toInt(), 0xFFC62833.toInt())
        "shiv" -> Style(0xFFB9CBDD.toInt(), 0xFF8CA2BC.toInt(), 0xFFD9822B.toInt(), 0xFFA55B14.toInt(), 0xFF6B4A2F.toInt())
        "narayan" -> Style(0xFF7FA8E0.toInt(), 0xFF587FBC.toInt(), 0xFFF7C62F.toInt(), 0xFFC89411.toInt(), 0xFF8E2C8C.toInt())
        "krishna" -> Style(0xFF78A4E4.toInt(), 0xFF527CC0.toInt(), 0xFFFFCE33.toInt(), 0xFFCD970C.toInt(), 0xFF1F8A70.toInt())
        "ram" -> Style(0xFF86B7C4.toInt(), 0xFF5E909F.toInt(), 0xFFF29A1F.toInt(), 0xFFBF700A.toInt(), 0xFF2F8F5B.toInt())
        "durga" -> Style(0xFFF6C08F.toInt(), 0xFFD6996A.toInt(), 0xFFC1121F.toInt(), 0xFF870A14.toInt(), 0xFFF2C14E.toInt())
        "lakshmi" -> Style(0xFFF8C9A0.toInt(), 0xFFDAA277.toInt(), 0xFFD7263D.toInt(), 0xFF9C142A.toInt(), 0xFF1F8A70.toInt())
        "hanuman" -> Style(0xFFEE7B35.toInt(), 0xFFC4561A.toInt(), 0xFFD7263D.toInt(), 0xFF98142A.toInt(), 0xFFF2C14E.toInt())
        else -> Style(0xFFF8CDA8.toInt(), 0xFFD9A782.toInt(), 0xFFFBF7EC.toInt(), 0xFFD8CDB0.toInt(), 0xFFF2C14E.toInt())
    }

    private fun isDevi(id: String) = id == "durga" || id == "lakshmi" || id == "saraswati"

    /** Seated darshan: seat layer first, then the figure. */
    fun draw(c: Canvas, id: String, eyesClosed: Boolean) {
        drawSeatLayer(c, id)
        drawFigure(c, id, eyesClosed)
    }

    fun drawSeatLayer(c: Canvas, id: String) {
        drawBehind(c, id, styleOf(id))
        drawSeat(c, id)
    }

    fun drawFigure(c: Canvas, id: String, eyesClosed: Boolean) {
        val s = styleOf(id)
        drawBackArms(c, id, s)
        drawHairBack(c, id)
        drawTorso(c, id, s)
        drawLegs(c, s)
        drawNecklaces(c, id)
        drawHead(c, id, s, eyesClosed, true)
        drawCrown(c, id)
        drawFrontArms(c, id, s)
    }

    /** Cached torso/legs/back-arms/front-arms layer (excludes head & dynamic blessing palm so they animate live!). */
    fun drawFigureBodyOnly(c: Canvas, id: String) {
        val s = styleOf(id)
        drawBackArms(c, id, s)
        drawHairBack(c, id)
        drawTorso(c, id, s)
        drawLegs(c, s)
        drawNecklaces(c, id)
        drawFrontArms(c, id, s)
    }

    /** Cached head + crown layer without baked eyes so pupils track touches & blink naturally! */
    fun drawHeadNoEyes(c: Canvas, id: String) {
        val s = styleOf(id)
        when (id) {
            "ganesh" -> drawGaneshHead(c, s, closed = false, withModak = true, drawEyes = false)
            "hanuman" -> drawHanumanHead(c, s, closed = false, drawEyes = false)
            else -> drawFace(c, id, s, closed = false, drawEyes = false)
        }
        drawCrown(c, id)
    }

    /** Returns the blessing palm anchor in deity local art coordinates, or null for flute/veena/lotus poses. */
    fun blessingPalmAnchor(id: String): Pair<Float, Float>? = when (id) {
        "ganesh" -> 196f to -430f
        "shiv" -> 205f to -432f
        "ram" -> 205f to -432f
        "durga" -> 188f to -420f
        "lakshmi" -> 190f to -420f
        "hanuman" -> 200f to -437f
        else -> null
    }

    /** Draws smooth, respectful live gaze eyes & serene blinking directly over the cached head bitmap. */
    fun drawLiveEyes(
        c: Canvas,
        id: String,
        lookX: Float,
        lookY: Float,
        closed: Boolean,
        blessingPulse: Float
    ) {
        val s = styleOf(id)
        val ey = if (id == "ganesh") -690f else -680f
        val spread = if (id == "ganesh") 56f else if (id == "hanuman") 44f else 45f
        val ew = if (id == "ganesh" || id == "hanuman") 24f else 27f
        val gx = lookX.coerceIn(-1f, 1f) * 8.5f
        val gy = lookY.coerceIn(-1f, 1f) * 4.5f

        for (side in intArrayOf(-1, 1)) {
            val ex = side * spread
            if (closed) {
                curve(c, ex - ew, ey - 2f, ex, ey + 14f, ex + ew, ey - 2f, ink, 6.2f)
                // Gentle serenity lash line
                if (blessingPulse > 0.25f) {
                    curve(c, ex - ew * 0.7f, ey + 5f, ex, ey + 18f, ex + ew * 0.7f, ey + 5f, goldLight, 2.5f)
                }
            } else {
                path.reset()
                path.moveTo(ex - ew, ey + 2f)
                path.quadTo(ex, ey - ew * 0.82f, ex + ew, ey - 2f)
                path.quadTo(ex, ey + ew * 0.56f, ex - ew, ey + 2f)
                path.close()
                filled(c, white, 0)
                // Smooth tracking iris & specular spark
                dot(c, ex + gx, ey - 1f + gy, ew * 0.36f, 0xFF2A1610.toInt())
                dot(c, ex + gx + ew * 0.12f, ey - ew * 0.14f + gy, ew * 0.11f, white)
                curve(c, ex - ew - 6f, ey + 5f, ex, ey - ew * 0.92f, ex + ew + 8f, ey - 6f, ink, 7f)
            }
        }
        // Subtle smile highlight glow when pleased
        if (blessingPulse > 0.1f && id != "ganesh" && id != "hanuman") {
            val a = (blessingPulse.coerceIn(0f, 1f) * 70f).toInt()
            oval(c, -62f - 22f, -650f, -62f + 22f, -624f, android.graphics.Color.argb(a, 255, 196, 120))
            oval(c, 62f - 22f, -650f, 62f + 22f, -624f, android.graphics.Color.argb(a, 255, 196, 120))
        }
        // Gentle sacred tilak shimmer during aarti/blessing for Shiv Ji (third eye aura)
        if (id == "shiv" && blessingPulse > 0.08f) {
            val a = (blessingPulse.coerceIn(0f, 1f) * 165f).toInt()
            dot(c, 0f, -737f, 18f + blessingPulse * 14f, android.graphics.Color.argb(a / 2, 255, 224, 130))
            dot(c, 0f, -737f, 7f + blessingPulse * 3f, android.graphics.Color.argb(a, 255, 248, 220))
        }
        // Tiny warm gold gleam on Ganesh Ji's modak on blessing
        if (id == "ganesh" && blessingPulse > 0.08f) {
            val a = (blessingPulse.coerceIn(0f, 1f) * 140f).toInt()
            dot(c, -76f, -492f, 22f + blessingPulse * 18f, android.graphics.Color.argb(a / 2, 255, 220, 110))
        }
        // Suppress unused warning cleanly
        @Suppress("UNUSED_VARIABLE")
        val unusedSkin = s.skin
    }

    /** Soft animated aura & gentle lift over the raised abhaya mudra palm. */
    fun drawDynamicBlessingGlow(c: Canvas, id: String, pulse: Float, liftPx: Float) {
        if (pulse <= 0.02f) return
        val anchor = blessingPalmAnchor(id) ?: (0f to -450f)
        val x = anchor.first
        val y = anchor.second - liftPx
        val p = pulse.coerceIn(0f, 1f)
        val s = styleOf(id)
        if (blessingPalmAnchor(id) != null && liftPx > 1f) {
            c.save()
            c.translate(0f, -liftPx * 0.45f)
            blessingPalm(c, s, x, anchor.second)
            c.restore()
        }
        val aOuter = (p * 95f).toInt()
        val aRing = (p * 170f).toInt()
        dot(c, x, y - 10f, 38f + (1f - p) * 95f, android.graphics.Color.argb(aOuter / 2, 255, 224, 130))
        c.drawCircle(x, y - 10f, 24f + (1f - p) * 85f, stroke(android.graphics.Color.argb(aRing, 255, 240, 170), 4.5f))
    }

    private fun drawHead(c: Canvas, id: String, s: Style, closed: Boolean, withModak: Boolean) {
        when (id) {
            "ganesh" -> drawGaneshHead(c, s, closed, withModak, drawEyes = true)
            "hanuman" -> drawHanumanHead(c, s, closed, drawEyes = true)
            else -> drawFace(c, id, s, closed, drawEyes = true)
        }
    }

    // ------------------------------------------------------------------ shayan (resting)

    /** Resting on a decorated bed under a quilt. Fits x [-600, 600], y [-720, 40]. */
    fun drawRecline(c: Canvas, id: String) {
        val s = styleOf(id)
        drawRestingBackground(c, id, s)
        drawBed(c, id)

        oval(c, -570f, -390f, -330f, -185f, 0xFFEBD9A8.toInt())
        oval(c, -540f, -300f, -165f, -140f, 0xFFFDF3D6.toInt())
        curve(c, -510f, -185f, -360f, -150f, -200f, -185f, gold, 9f)

        drawRestingHair(c, id)

        oval(c, -200f, -305f, -20f, -150f, s.skin)
        if (isDevi(id)) oval(c, -140f, -285f, -20f, -150f, s.cloth)

        // quilt over the resting form
        val quilt = if (id == "saraswati") 0xFFF1DFAE.toInt() else s.cloth
        path.reset()
        path.moveTo(-95f, -140f)
        path.lineTo(-95f, -262f)
        path.cubicTo(0f, -335f, 110f, -325f, 190f, -270f)
        path.cubicTo(250f, -235f, 330f, -305f, 400f, -288f)
        path.cubicTo(452f, -275f, 468f, -222f, 468f, -150f)
        path.quadTo(190f, -122f, -95f, -140f)
        path.close()
        filled(c, quilt, s.clothDark)
        curve(c, -95f, -262f, -52f, -200f, -88f, -142f, gold, 24f)
        curve(c, -50f, -175f, 200f, -155f, 462f, -178f, gold, 10f)
        for (k in 0..6) dot(c, -20f + k * 72f, -212f, 9f, goldLight)

        // feet peeking out and one relaxed hand
        oval(c, 446f, -214f, 516f, -168f, s.skin)
        for (k in 0..2) dot(c, 514f, -204f + k * 13f, 9f, s.skin)
        curve(c, 466f, -212f, 480f, -190f, 466f, -170f, gold, 10f)
        segment(c, -95f, -245f, 20f, -230f, s.skin, 46f)
        segment(c, 20f, -230f, 110f, -250f, s.skin, 38f)
        dot(c, 78f, -243f, 23f, gold)
        oval(c, 96f, -274f, 160f, -236f, s.skin)
        for (k in 0..2) curve(c, 124f, -266f + k * 9f, 144f, -267f + k * 9f, 160f, -260f + k * 8f, s.shade, 3f)

        if (id == "shiv") {
            curve(c, -190f, -250f, -90f, -150f, 0f, -250f, 0xFF3E4A2A.toInt(), 26f)
            oval(c, -28f, -292f, 28f, -244f, 0xFF55643A.toInt())
        }
        if (!isDevi(id) && id != "shiv" && id != "ganesh") {
            for (i in 0..12) {
                val u = i / 12f
                dot(c, -175f + 130f * u, -268f + 4f * u * (1f - u) * 100f, 12f, if (i % 2 == 0) white else 0xFFFFB32C.toInt())
            }
        }
        if (id == "krishna") {
            segment(c, 110f, -292f, 360f, -262f, 0xFF8A5A24.toInt(), 26f)
            segment(c, 110f, -292f, 360f, -262f, 0xFFE0B45C.toInt(), 17f)
            for (k in 0..5) dot(c, 190f + k * 24f, -282f + k * 2.9f, 4f, ink)
        }

        c.save()
        headFrame(c, id)
        drawHead(c, id, s, true, false)
        drawCrown(c, id)
        c.restore()
    }

    /** Places the upright head art (centre 0,-680) on the pillow. */
    private fun headFrame(c: Canvas, id: String) {
        if (id == "ganesh") {
            // propped a little higher so the wide ears stay on the pillow
            c.translate(-245f, -345f)
            c.rotate(-40f)
            c.scale(0.80f, 0.80f)
        } else {
            c.translate(-250f, -300f)
            c.rotate(-68f)
            c.scale(0.95f, 0.95f)
        }
        c.translate(0f, 680f)
    }

    private fun drawRestingHair(c: Canvas, id: String) {
        if (id == "shiv") {
            val lock = 0xFF5A3418.toInt()
            for (k in 0..2) {
                path.reset()
                path.moveTo(-270f, -300f + k * 14f)
                path.cubicTo(-190f, -285f + k * 30f, -240f + k * 40f, -190f + k * 8f, -130f + k * 34f, -205f + k * 18f)
                c.drawPath(path, stroke(lock, 24f - k * 4f))
            }
            return
        }
        if (id == "ganesh" || id == "hanuman") return
        path.reset()
        path.moveTo(-300f, -410f)
        path.cubicTo(-190f, -440f, -105f, -360f, -110f, -285f)
        path.cubicTo(-112f, -240f, -70f, -225f, -50f, -192f)
        path.cubicTo(-120f, -185f, -150f, -215f, -190f, -205f)
        path.cubicTo(-250f, -175f, -340f, -205f, -350f, -270f)
        path.close()
        filled(c, 0xFF1E1420.toInt(), 0)
    }

    private fun drawBed(c: Canvas, id: String) {
        path.reset()
        path.moveTo(-592f, -40f)
        path.lineTo(-592f, -320f)
        path.cubicTo(-592f, -430f, -505f, -460f, -475f, -370f)
        path.lineTo(-475f, -40f)
        path.close()
        filled(c, gold, goldDark)
        path.reset()
        path.moveTo(592f, -40f)
        path.lineTo(592f, -225f)
        path.cubicTo(592f, -315f, 515f, -325f, 500f, -250f)
        path.lineTo(500f, -40f)
        path.close()
        filled(c, gold, goldDark)
        dot(c, -540f, -410f, 24f, red)
        dot(c, 548f, -290f, 20f, red)
        segment(c, -545f, -40f, -545f, 14f, goldDark, 48f)
        segment(c, 545f, -40f, 545f, 14f, goldDark, 48f)
        fill.color = goldDark
        rect.set(-580f, -94f, 580f, -28f)
        c.drawRoundRect(rect, 22f, 22f, fill)
        fill.color = gold
        rect.set(-562f, -86f, 562f, -44f)
        c.drawRoundRect(rect, 14f, 14f, fill)
        for (i in -9..9) dot(c, i * 56f, -65f, 9f, if (i % 2 == 0) red else green)

        if (id == "narayan") {
            // Shesha coils form the bed
            for (k in 0..1) {
                val top = -172f + k * 44f
                fill.color = if (k == 0) 0xFF6F8F7A.toInt() else 0xFF52705F.toInt()
                rect.set(-550f + k * 18f, top, 550f - k * 18f, top + 52f)
                c.drawRoundRect(rect, 26f, 26f, fill)
                for (i in -9..9) curve(c, i * 55f - 20f, top + 8f, i * 55f + 8f, top + 26f, i * 55f - 20f, top + 44f, 0xFFB7CDB9.toInt(), 4f)
            }
        } else {
            fill.color = 0xFF7A1F3A.toInt()
            rect.set(-548f, -170f, 548f, -84f)
            c.drawRoundRect(rect, 40f, 40f, fill)
            segment(c, -515f, -122f, 515f, -122f, gold, 9f)
        }
    }

    private fun stand(c: Canvas, x: Float, y: Float) {
        segment(c, x, -90f, x, y, goldDark, 22f)
        oval(c, x - 48f, y - 16f, x + 48f, y + 14f, gold)
    }

    /** Sheshnag: coiled neck and a five-hooded canopy over the resting head. */
    private fun drawShesha(c: Canvas) {
        val body = 0xFF52705F.toInt()
        val hood = 0xFF6F8F7A.toInt()
        val belly = 0xFFB7CDB9.toInt()
        curve(c, -505f, -100f, -590f, -270f, -440f, -380f, body, 90f)

        val cx = -340f
        val cy = -335f
        val xs = floatArrayOf(-540f, -488f, -386f, -270f, -176f)
        val ys = floatArrayOf(-378f, -480f, -538f, -532f, -468f)
        path.reset()
        path.moveTo(cx, cy)
        for (i in xs.indices) path.lineTo(xs[i], ys[i])
        path.close()
        filled(c, hood, 0)
        for (i in xs.indices) {
            val angle = -64f + i * 31f
            c.save()
            c.translate(xs[i], ys[i])
            c.rotate(angle)
            segment(c, 0f, -48f, 0f, -70f, red, 6f)
            segment(c, 0f, -68f, -10f, -80f, red, 4f)
            segment(c, 0f, -68f, 10f, -80f, red, 4f)
            oval(c, -48f, -56f, 48f, 62f, hood)
            oval(c, -20f, -4f, 20f, 58f, belly)
            dot(c, -18f, -24f, 8f, goldLight)
            dot(c, 18f, -24f, 8f, goldLight)
            dot(c, -18f, -24f, 3f, ink)
            dot(c, 18f, -24f, 3f, ink)
            c.restore()
        }
    }

    /** Vahana and ornaments that wait beside the bed. */
    private fun drawRestingBackground(c: Canvas, id: String, s: Style) {
        when (id) {
            "durga" -> {
                trishul(c, 70f, -100f, -640f, false)
                c.save()
                c.translate(60f, -150f)
                drawBehind(c, id, s)
                c.restore()
            }
            "saraswati" -> {
                segment(c, 500f, -250f, 500f, -610f, 0xFF7A3E12.toInt(), 36f)
                segment(c, 500f, -250f, 500f, -610f, 0xFFB86A22.toInt(), 22f)
                for (k in -1..1) segment(c, 500f + k * 8f, -280f, 500f + k * 6f, -600f, goldLight, 3f)
                dot(c, 500f, -622f, 40f, 0xFF8A4A16.toInt())
                dot(c, 500f, -622f, 24f, 0xFFC97A2B.toInt())
                dot(c, 500f, -300f, 76f, 0xFF8A4A16.toInt())
                dot(c, 500f, -300f, 56f, 0xFFC97A2B.toInt())
                c.drawCircle(500f, -300f, 34f, stroke(goldLight, 7f))
                c.save()
                c.translate(-70f, -185f)
                drawBehind(c, id, s)
                c.restore()
            }
            "hanuman" -> {
                gada(c, 520f, -230f, 1.3f)
                c.save()
                c.translate(20f, -40f)
                drawBehind(c, id, s)
                c.restore()
            }
            "shiv" -> trishul(c, 515f, -40f, -680f, true)
            "ram" -> bow(c, 520f, -390f, 1.1f)
            "lakshmi" -> {
                curve(c, 360f, -300f, 330f, -220f, 350f, -110f, green, 14f)
                curve(c, 470f, -340f, 500f, -240f, 450f, -110f, green, 14f)
                lotusBloom(c, 360f, -300f, 1.25f)
                lotusBloom(c, 470f, -340f, 1.0f)
            }
            "ganesh" -> {
                // Mushak resting by the footboard
                oval(c, 455f, -385f, 575f, -300f, 0xFF9C93A3.toInt())
                dot(c, 458f, -362f, 34f, 0xFF9C93A3.toInt())
                dot(c, 448f, -398f, 18f, 0xFFD9A8B4.toInt())
                curve(c, 436f, -362f, 448f, -352f, 460f, -362f, ink, 5f)
                curve(c, 570f, -340f, 600f, -300f, 560f, -285f, 0xFF9C93A3.toInt(), 9f)
            }
            "narayan" -> {
                drawShesha(c)
                stand(c, 505f, -312f)
                chakra(c, 505f, -386f)
                stand(c, 372f, -278f)
                shankh(c, 372f, -340f, 0.9f)
            }
        }
    }

    // ------------------------------------------------------------------ primitives

    private fun dot(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        c.drawCircle(x, y, r, fill)
    }

    private fun oval(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill.color = color
        rect.set(l, t, r, b)
        c.drawOval(rect, fill)
    }

    private fun stroke(color: Int, width: Float): Paint {
        line.color = color
        line.strokeWidth = width
        return line
    }

    private fun segment(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, w: Float) {
        c.drawLine(x1, y1, x2, y2, stroke(color, w))
    }

    private fun curve(c: Canvas, x1: Float, y1: Float, qx: Float, qy: Float, x2: Float, y2: Float, color: Int, w: Float) {
        path.reset()
        path.moveTo(x1, y1)
        path.quadTo(qx, qy, x2, y2)
        c.drawPath(path, stroke(color, w))
    }

    private fun filled(c: Canvas, color: Int, outline: Int) {
        fill.color = color
        c.drawPath(path, fill)
        if (outline != 0) c.drawPath(path, stroke(outline, 5f))
    }

    private fun petal(c: Canvas, cx: Float, cy: Float, angle: Float, len: Float, wid: Float, color: Int) {
        c.save()
        c.translate(cx, cy)
        c.rotate(angle)
        path.reset()
        path.moveTo(0f, 0f)
        path.cubicTo(-wid, -len * 0.35f, -wid * 0.55f, -len * 0.85f, 0f, -len)
        path.cubicTo(wid * 0.55f, -len * 0.85f, wid, -len * 0.35f, 0f, 0f)
        path.close()
        filled(c, color, 0x55801040)
        c.restore()
    }

    private fun lotusBloom(c: Canvas, x: Float, y: Float, s: Float) {
        for (a in intArrayOf(-66, 66, -40, 40)) petal(c, x, y, a.toFloat(), 74f * s, 26f * s, 0xFFEC5F99.toInt())
        for (a in intArrayOf(-18, 18, 0)) petal(c, x, y, a.toFloat(), 90f * s, 28f * s, 0xFFF78DB7.toInt())
        oval(c, x - 26f * s, y - 16f * s, x + 26f * s, y + 8f * s, gold)
    }

    // ------------------------------------------------------------------ behind & seat

    private fun drawBehind(c: Canvas, id: String, s: Style) {
        when (id) {
            "durga" -> {
                // lion vahana resting beside the seat
                oval(c, 300f, -250f, 470f, -40f, 0xFFD08A2C.toInt())
                for (i in 0 until 20) petal(c, 362f, -238f, i * 18f, 158f, 34f, if (i % 2 == 0) 0xFFA5561A.toInt() else 0xFF7E3C0E.toInt())
                for (i in 0 until 16) petal(c, 362f, -238f, i * 22.5f + 9f, 118f, 34f, 0xFFC4741F.toInt())
                for (side in intArrayOf(-1, 1)) petal(c, 362f + side * 46f, -292f, side * 28f, 56f, 28f, 0xFFD9922F.toInt())
                path.reset()
                path.moveTo(362f, -320f)
                path.cubicTo(440f, -320f, 448f, -250f, 420f, -205f)
                path.cubicTo(412f, -160f, 390f, -135f, 362f, -132f)
                path.cubicTo(334f, -135f, 312f, -160f, 304f, -205f)
                path.cubicTo(276f, -250f, 284f, -320f, 362f, -320f)
                path.close()
                filled(c, 0xFFE9A83F.toInt(), 0xFFA5561A.toInt())
                for (side in intArrayOf(-1, 1)) {
                    val ex = 362f + side * 34f
                    curve(c, ex - 24f, -262f - side * 6f, ex, -282f, ex + 24f, -262f + side * 6f, 0xFF6A2E0A.toInt(), 9f)
                    oval(c, ex - 17f, -260f, ex + 17f, -240f, 0xFFFFE08A.toInt())
                    dot(c, ex, -250f, 7f, ink)
                }
                curve(c, 362f, -262f, 354f, -230f, 348f, -212f, 0xFFB97322.toInt(), 6f)
                oval(c, 318f, -208f, 366f, -160f, 0xFFF8DFA8.toInt())
                oval(c, 358f, -208f, 406f, -160f, 0xFFF8DFA8.toInt())
                path.reset()
                path.moveTo(340f, -212f)
                path.lineTo(384f, -212f)
                path.lineTo(362f, -188f)
                path.close()
                filled(c, 0xFF4A2410.toInt(), 0)
                segment(c, 362f, -190f, 362f, -172f, ink, 5f)
                curve(c, 336f, -162f, 362f, -150f, 388f, -162f, ink, 6f)
                for (side in intArrayOf(-1, 1)) {
                    for (k in 0..2) {
                        dot(c, 362f + side * (16f + k * 10f), -183f + (k % 2) * 8f, 2.5f, ink)
                        segment(c, 362f + side * 40f, -186f + k * 9f, 362f + side * 96f, -198f + k * 18f, goldLight, 3f)
                    }
                }
                for (px in floatArrayOf(318f, 420f)) {
                    oval(c, px - 46f, -76f, px + 46f, -22f, 0xFFE9A83F.toInt())
                    for (k in -1..1) segment(c, px + k * 18f, -46f, px + k * 18f, -30f, 0xFFA5561A.toInt(), 5f)
                }
            }
            "hanuman" -> {
                path.reset()
                path.moveTo(150f, -120f)
                path.cubicTo(520f, -130f, 500f, -620f, 330f, -640f)
                path.cubicTo(220f, -650f, 250f, -500f, 340f, -520f)
                c.drawPath(path, stroke(s.shade, 52f))
                c.drawPath(path, stroke(s.skin, 34f))
                dot(c, 340f, -520f, 32f, s.shade)
            }
            "saraswati" -> {
                // white hamsa (swan)
                oval(c, 250f, -190f, 460f, -60f, white)
                curve(c, 410f, -140f, 480f, -270f, 400f, -300f, white, 38f)
                dot(c, 398f, -302f, 30f, white)
                segment(c, 378f, -300f, 340f, -288f, 0xFFF29A1F.toInt(), 18f)
                dot(c, 396f, -310f, 6f, ink)
                curve(c, 300f, -140f, 370f, -100f, 430f, -135f, 0xFFD9D2C0.toInt(), 8f)
            }
        }
    }

    private fun drawSeat(c: Canvas, id: String) {
        // golden pedestal
        fill.color = goldDark
        rect.set(-370f, -54f, 370f, 30f)
        c.drawRoundRect(rect, 26f, 26f, fill)
        fill.color = gold
        rect.set(-348f, -46f, 348f, 8f)
        c.drawRoundRect(rect, 18f, 18f, fill)
        for (i in -6..6) dot(c, i * 52f, -18f, 11f, if (i % 2 == 0) red else green)

        when (id) {
            "shiv" -> {
                oval(c, -370f, -170f, 370f, -30f, 0xFFE0A04A.toInt())
                for (i in -5..5) {
                    curve(c, i * 62f - 14f, -150f, i * 62f + 14f, -110f, i * 62f - 6f, -62f, 0xFF4A2A12.toInt(), 13f)
                }
            }
            "hanuman" -> {
                oval(c, -350f, -140f, 350f, -38f, 0xFF8C1C24.toInt())
                c.drawOval(rect, stroke(gold, 10f))
            }
            else -> {
                for (i in -5..5) petal(c, i * 62f, -50f, i * 9f, 112f, 46f, 0xFFD94E86.toInt())
                for (i in -4..4) petal(c, i * 70f + 2f, -46f, i * 7f, 84f, 40f, 0xFFF58AB5.toInt())
            }
        }
    }

    // ------------------------------------------------------------------ body

    private fun drawHairBack(c: Canvas, id: String) {
        val dark = 0xFF1E1420.toInt()
        if (isDevi(id) || id == "krishna" || id == "ram" || id == "narayan") {
            val drop = if (isDevi(id)) -330f else -500f
            path.reset()
            path.moveTo(0f, -790f)
            path.cubicTo(-185f, -790f, -135f, -600f, -180f, drop)
            path.quadTo(-90f, drop - 40f, -55f, -560f)
            path.lineTo(55f, -560f)
            path.quadTo(90f, drop - 40f, 180f, drop)
            path.cubicTo(135f, -600f, 185f, -790f, 0f, -790f)
            path.close()
            filled(c, dark, 0)
        }
        if (id == "shiv") {
            val lock = 0xFF5A3418.toInt()
            for (side in intArrayOf(-1, 1)) {
                path.reset()
                path.moveTo(side * 80f, -735f)
                path.cubicTo(side * 158f, -692f, side * 92f, -620f, side * 150f, -562f)
                c.drawPath(path, stroke(lock, 26f))
                path.reset()
                path.moveTo(side * 88f, -722f)
                path.cubicTo(side * 196f, -702f, side * 140f, -598f, side * 208f, -556f)
                c.drawPath(path, stroke(lock, 17f))
            }
        }
    }

    private fun drawTorso(c: Canvas, id: String, s: Style) {
        path.reset()
        path.moveTo(-42f, -590f)
        path.cubicTo(-110f, -572f, -168f, -560f, -172f, -505f)
        path.cubicTo(-150f, -420f, -108f, -350f, -122f, -250f)
        path.lineTo(122f, -250f)
        path.cubicTo(108f, -350f, 150f, -420f, 172f, -505f)
        path.cubicTo(168f, -560f, 110f, -572f, 42f, -590f)
        path.close()
        filled(c, s.skin, s.shade)

        if (isDevi(id)) {
            path.reset()
            path.moveTo(-150f, -520f)
            path.quadTo(0f, -478f, 150f, -520f)
            path.lineTo(112f, -360f)
            path.lineTo(122f, -250f)
            path.lineTo(-122f, -250f)
            path.lineTo(-112f, -360f)
            path.close()
            filled(c, s.cloth, s.clothDark)
            curve(c, 140f, -540f, -20f, -420f, -110f, -270f, s.clothDark, 46f)
            curve(c, 140f, -540f, -20f, -420f, -110f, -270f, gold, 8f)
        } else {
            curve(c, -135f, -540f, 0f, -420f, 112f, -285f, s.sash, 36f)
            curve(c, -135f, -540f, 0f, -420f, 112f, -285f, goldLight, 6f)
            dot(c, 0f, -330f, 6f, s.shade)
        }
        fill.color = goldDark
        rect.set(-132f, -292f, 132f, -246f)
        c.drawRoundRect(rect, 18f, 18f, fill)
        fill.color = gold
        rect.set(-124f, -286f, 124f, -258f)
        c.drawRoundRect(rect, 12f, 12f, fill)
        dot(c, 0f, -270f, 20f, red)
    }

    private fun drawLegs(c: Canvas, s: Style) {
        path.reset()
        path.moveTo(-125f, -262f)
        path.cubicTo(-230f, -250f, -340f, -190f, -338f, -122f)
        path.cubicTo(-330f, -62f, -190f, -62f, 0f, -84f)
        path.cubicTo(190f, -62f, 330f, -62f, 338f, -122f)
        path.cubicTo(340f, -190f, 230f, -250f, 125f, -262f)
        path.close()
        filled(c, s.cloth, s.clothDark)
        curve(c, -300f, -130f, -130f, -90f, 60f, -140f, s.clothDark, 10f)
        curve(c, 300f, -130f, 130f, -90f, -60f, -140f, s.clothDark, 10f)
        for (i in -2..2) curve(c, i * 18f, -250f, i * 34f, -170f, i * 40f, -90f, s.clothDark, 6f)
        curve(c, -318f, -96f, -160f, -66f, 0f, -86f, gold, 12f)
        curve(c, 318f, -96f, 160f, -66f, 0f, -86f, gold, 12f)
        // resting foot with anklet
        oval(c, -48f, -122f, 80f, -76f, s.skin)
        curve(c, -30f, -118f, -14f, -100f, -30f, -82f, gold, 12f)
    }

    private fun drawNecklaces(c: Canvas, id: String) {
        curve(c, -62f, -572f, 0f, -500f, 62f, -572f, gold, 18f)
        curve(c, -88f, -562f, 0f, -430f, 88f, -562f, gold, 9f)
        dot(c, 0f, -497f, 19f, if (id == "shiv") 0xFF5A3418.toInt() else red)
        if (id == "shiv") {
            for (i in -5..5) dot(c, i * 17f, -455f - (25 - i * i) * 1.4f, 10f, 0xFF7A3E22.toInt())
            // Vasuki serpent
            curve(c, -70f, -585f, 0f, -520f, 75f, -590f, 0xFF3E4A2A.toInt(), 30f)
            curve(c, 75f, -590f, 165f, -640f, 140f, -705f, 0xFF3E4A2A.toInt(), 28f)
            oval(c, 112f, -750f, 176f, -690f, 0xFF55643A.toInt())
            dot(c, 132f, -724f, 6f, goldLight)
            dot(c, 158f, -724f, 6f, goldLight)
        }
        if (id == "narayan" || id == "krishna" || id == "ram" || id == "hanuman") {
            val bloom = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFB32C.toInt(), 0xFFEF476F.toInt())
            for (i in 0..24) {
                val u = i / 24f
                val x = -140f + 280f * u
                val y = -545f + 4f * u * (1f - u) * 340f
                dot(c, x, y, 15f, bloom[i % 3])
            }
        }
        if (isDevi(id)) {
            val bloom = if (id == "saraswati") intArrayOf(white, gold) else intArrayOf(0xFFFFB32C.toInt(), 0xFFFF7A1A.toInt())
            for (i in 0..20) {
                val u = i / 20f
                dot(c, -115f + 230f * u, -550f + 4f * u * (1f - u) * 260f, 13f, bloom[i % 2])
            }
        }
    }

    // ------------------------------------------------------------------ heads

    private fun eye(c: Canvas, x: Float, y: Float, w: Float, closed: Boolean) {
        if (closed) {
            curve(c, x - w, y - 2f, x, y + 14f, x + w, y - 2f, ink, 6f)
            return
        }
        path.reset()
        path.moveTo(x - w, y + 2f)
        path.quadTo(x, y - w * 0.82f, x + w, y - 2f)
        path.quadTo(x, y + w * 0.56f, x - w, y + 2f)
        path.close()
        filled(c, white, 0)
        dot(c, x, y - 1f, w * 0.36f, 0xFF2A1610.toInt())
        dot(c, x + w * 0.12f, y - w * 0.14f, w * 0.11f, white)
        curve(c, x - w - 6f, y + 5f, x, y - w * 0.92f, x + w + 8f, y - 6f, ink, 7f)
    }

    private fun drawFace(c: Canvas, id: String, s: Style, closed: Boolean, drawEyes: Boolean = true) {
        fill.color = s.shade
        c.drawRect(-40f, -620f, 40f, -575f, fill)
        // ears + earrings
        for (side in intArrayOf(-1, 1)) {
            oval(c, side * 98f - 22f, -700f, side * 98f + 22f, -640f, s.skin)
            dot(c, side * 108f, -626f, 19f, gold)
            dot(c, side * 108f, -602f, 10f, if (isDevi(id)) red else goldLight)
        }
        path.reset()
        path.moveTo(0f, -778f)
        path.cubicTo(72f, -778f, 104f, -728f, 100f, -674f)
        path.cubicTo(96f, -622f, 44f, -582f, 0f, -578f)
        path.cubicTo(-44f, -582f, -96f, -622f, -100f, -674f)
        path.cubicTo(-104f, -728f, -72f, -778f, 0f, -778f)
        path.close()
        filled(c, s.skin, s.shade)

        for (side in intArrayOf(-1, 1)) {
            curve(c, side * 16f, -704f, side * 48f, -724f, side * 82f, -704f, 0xFF4A2A1C.toInt(), 6f)
            if (drawEyes) eye(c, side * 45f, -680f, 27f, closed)
            oval(c, side * 62f - 20f, -650f, side * 62f + 20f, -626f, 0x22E8416B)
        }
        curve(c, -3f, -682f, -10f, -650f, -13f, -640f, s.shade, 5f)
        curve(c, -13f, -640f, 0f, -630f, 13f, -640f, s.shade, 5f)
        // gentle smile
        path.reset()
        path.moveTo(-36f, -616f)
        path.quadTo(-12f, -622f, 0f, -615f)
        path.quadTo(12f, -622f, 36f, -616f)
        path.quadTo(0f, -588f, -36f, -616f)
        path.close()
        filled(c, 0xFFC4475A.toInt(), 0)
        curve(c, -38f, -618f, 0f, -602f, 38f, -618f, 0xFF8E2538.toInt(), 4f)

        when (id) {
            "shiv" -> {
                for (k in 0..2) segment(c, -46f, -750f + k * 11f, 46f, -750f + k * 11f, white, 5f)
                oval(c, -8f, -757f, 8f, -718f, red)
                dot(c, 0f, -737f, 4f, goldLight)
            }
            "narayan", "krishna", "ram" -> {
                curve(c, -18f, -756f, -16f, -704f, 0f, -702f, white, 7f)
                curve(c, 18f, -756f, 16f, -704f, 0f, -702f, white, 7f)
                segment(c, 0f, -752f, 0f, -706f, red, 7f)
            }
            else -> {
                dot(c, 0f, -726f, 11f, red)
                segment(c, 0f, -778f, 0f, -748f, red, 7f)
                c.drawCircle(-18f, -636f, 9f, stroke(gold, 4f))
            }
        }
    }

    private fun drawGaneshHead(c: Canvas, s: Style, closed: Boolean, withModak: Boolean, drawEyes: Boolean = true) {
        for (side in intArrayOf(-1, 1)) {
            path.reset()
            path.moveTo(side * 70f, -735f)
            path.cubicTo(side * 170f, -830f, side * 290f, -740f, side * 254f, -640f)
            path.cubicTo(side * 236f, -560f, side * 140f, -540f, side * 76f, -620f)
            path.close()
            filled(c, s.skin, s.shade)
            curve(c, side * 112f, -720f, side * 232f, -720f, side * 188f, -598f, 0xFFE98282.toInt(), 22f)
            dot(c, side * 200f, -570f, 17f, gold)
        }
        path.reset()
        path.moveTo(0f, -795f)
        path.cubicTo(100f, -795f, 120f, -715f, 100f, -650f)
        path.cubicTo(88f, -600f, 48f, -585f, 0f, -585f)
        path.cubicTo(-48f, -585f, -88f, -600f, -100f, -650f)
        path.cubicTo(-120f, -715f, -100f, -795f, 0f, -795f)
        path.close()
        filled(c, s.skin, s.shade)
        // tusks: one whole, one broken (Ekadanta)
        curve(c, -52f, -610f, -96f, -566f, -112f, -590f, white, 22f)
        segment(c, 52f, -610f, 76f, -578f, white, 24f)
        // trunk curving to the left, holding a modak
        path.reset()
        path.moveTo(0f, -660f)
        path.cubicTo(8f, -560f, 36f, -500f, 6f, -454f)
        path.cubicTo(-22f, -414f, -76f, -424f, -74f, -468f)
        c.drawPath(path, stroke(s.shade, 76f))
        c.drawPath(path, stroke(s.skin, 62f))
        for (k in 0..3) curve(c, -26f, -598f + k * 30f, 6f, -586f + k * 30f, 36f, -598f + k * 30f, s.shade, 5f)
        if (withModak) modak(c, -76f, -486f, 0.8f)

        for (side in intArrayOf(-1, 1)) {
            curve(c, side * 30f, -714f, side * 54f, -732f, side * 82f, -712f, 0xFF7A3E28.toInt(), 6f)
            if (drawEyes) eye(c, side * 56f, -690f, 24f, closed)
        }
        curve(c, -26f, -762f, -20f, -716f, 0f, -712f, goldLight, 8f)
        curve(c, 26f, -762f, 20f, -716f, 0f, -712f, goldLight, 8f)
        segment(c, 0f, -760f, 0f, -718f, red, 9f)
    }

    private fun drawHanumanHead(c: Canvas, s: Style, closed: Boolean, drawEyes: Boolean = true) {
        for (side in intArrayOf(-1, 1)) {
            oval(c, side * 118f - 34f, -715f, side * 118f + 34f, -642f, s.skin)
            dot(c, side * 118f, -678f, 16f, s.shade)
            dot(c, side * 122f, -628f, 19f, gold)
        }
        oval(c, -116f, -786f, 116f, -574f, s.skin)
        // soft heart-shaped face mask
        path.reset()
        path.moveTo(0f, -720f)
        path.cubicTo(52f, -766f, 106f, -714f, 82f, -660f)
        path.cubicTo(110f, -606f, 56f, -568f, 0f, -568f)
        path.cubicTo(-56f, -568f, -110f, -606f, -82f, -660f)
        path.cubicTo(-106f, -714f, -52f, -766f, 0f, -720f)
        path.close()
        filled(c, 0xFFF9C9A2.toInt(), s.shade)
        for (side in intArrayOf(-1, 1)) {
            curve(c, side * 16f, -702f, side * 46f, -720f, side * 76f, -702f, 0xFF6A2E12.toInt(), 7f)
            if (drawEyes) eye(c, side * 44f, -680f, 24f, closed)
        }
        dot(c, -9f, -642f, 5f, s.shade)
        dot(c, 9f, -642f, 5f, s.shade)
        curve(c, -44f, -614f, 0f, -578f, 44f, -614f, 0xFF8E2538.toInt(), 8f)
        curve(c, -44f, -614f, 0f, -606f, 44f, -614f, 0xFF8E2538.toInt(), 4f)
        segment(c, 0f, -770f, 0f, -718f, red, 14f)
    }

    // ------------------------------------------------------------------ crown

    private fun drawCrown(c: Canvas, id: String) {
        if (id == "shiv") {
            path.reset()
            path.moveTo(-100f, -722f)
            path.cubicTo(-110f, -800f, -60f, -812f, -58f, -835f)
            path.cubicTo(-92f, -930f, 92f, -930f, 58f, -835f)
            path.cubicTo(60f, -812f, 110f, -800f, 100f, -722f)
            path.quadTo(0f, -795f, -100f, -722f)
            path.close()
            filled(c, 0xFF5A3418.toInt(), 0xFF39200D.toInt())
            for (k in 0..3) curve(c, -66f + k * 6f, -780f - k * 30f, 0f, -808f - k * 30f, 66f - k * 6f, -780f - k * 30f, 0xFF8A5A30.toInt(), 8f)
            segment(c, -62f, -838f, 62f, -838f, 0xFF7A3E22.toInt(), 18f)
            // crescent moon
            curve(c, 44f, -892f, 118f, -860f, 108f, -790f, goldLight, 18f)
            // Ganga stream
            curve(c, -16f, -904f, -92f, -972f, -148f, -892f, 0xEE9FE3FF.toInt(), 12f)
            curve(c, -148f, -892f, -172f, -852f, -166f, -806f, 0xAA9FE3FF.toInt(), 8f)
            dot(c, -166f, -782f, 7f, 0xAA9FE3FF.toInt())
            dot(c, -158f, -756f, 5f, 0x889FE3FF.toInt())
            return
        }
        val top = when (id) {
            "narayan" -> -990f
            "ganesh", "durga" -> -965f
            "hanuman", "ram" -> -930f
            else -> -915f
        }
        val base = if (id == "ganesh") -778f else -752f
        path.reset()
        path.moveTo(-98f, base + 14f)
        path.cubicTo(-108f, base - 62f, -64f, base - 66f, -58f, base - 92f)
        path.cubicTo(-50f, top + 40f, -18f, top + 46f, 0f, top)
        path.cubicTo(18f, top + 46f, 50f, top + 40f, 58f, base - 92f)
        path.cubicTo(64f, base - 66f, 108f, base - 62f, 98f, base + 14f)
        path.quadTo(0f, base - 34f, -98f, base + 14f)
        path.close()
        filled(c, gold, goldDark)
        curve(c, -92f, base - 14f, 0f, base - 62f, 92f, base - 14f, goldDark, 10f)
        curve(c, -58f, base - 82f, 0f, base - 112f, 58f, base - 82f, goldDark, 9f)
        dot(c, 0f, base - 58f, 21f, red)
        dot(c, -50f, base - 46f, 11f, green)
        dot(c, 50f, base - 46f, 11f, green)
        dot(c, 0f, base - 130f, 13f, green)
        dot(c, 0f, top - 8f, 14f, goldLight)
        for (i in -4..4) dot(c, i * 21f, base - 18f + i * i * 1.6f, 7f, white)

        if (id == "krishna") {
            c.save()
            c.translate(20f, top + 75f)
            c.rotate(26f)
            oval(c, -40f, -170f, 40f, -14f, 0xFF1D8A55.toInt())
            oval(c, -28f, -146f, 28f, -58f, 0xFF29B6C8.toInt())
            oval(c, -17f, -128f, 17f, -78f, 0xFF1B3A8C.toInt())
            oval(c, -8f, -112f, 8f, -90f, gold)
            segment(c, 0f, -14f, 0f, 30f, goldLight, 7f)
            c.restore()
        }
    }

    // ------------------------------------------------------------------ arms & attributes

    /** Arm from shoulder through elbow to hand; side = -1 left of viewer, 1 right. */
    private fun arm(c: Canvas, s: Style, side: Int, sy: Float, ex: Float, ey: Float, hx: Float, hy: Float) {
        val sx = side * 148f
        segment(c, sx, sy, ex, ey, s.shade, 64f)
        segment(c, ex, ey, hx, hy, s.shade, 52f)
        segment(c, sx, sy, ex, ey, s.skin, 54f)
        segment(c, ex, ey, hx, hy, s.skin, 42f)
        val mx = sx + (ex - sx) * 0.45f
        val my = sy + (ey - sy) * 0.45f
        dot(c, mx, my, 29f, gold)
        dot(c, mx, my, 11f, red)
        val wx = hx + (ex - hx) * 0.2f
        val wy = hy + (ey - hy) * 0.2f
        dot(c, wx, wy, 26f, gold)
    }

    private fun fist(c: Canvas, s: Style, x: Float, y: Float) {
        dot(c, x, y, 31f, s.shade)
        dot(c, x, y, 27f, s.skin)
        for (k in -1..1) curve(c, x - 16f, y + k * 11f, x, y + k * 11f + 5f, x + 14f, y + k * 11f, s.shade, 3f)
    }

    /** Raised open palm (abhaya / blessing mudra). */
    private fun blessingPalm(c: Canvas, s: Style, x: Float, y: Float) {
        for (k in 0..3) {
            val fx = x - 24f + k * 16f
            segment(c, fx, y - 8f, fx, y - 66f + abs2(k - 1.4f) * 8f, s.shade, 17f)
            segment(c, fx, y - 8f, fx, y - 66f + abs2(k - 1.4f) * 8f, s.skin, 13f)
        }
        oval(c, x - 34f, y - 30f, x + 34f, y + 34f, s.skin)
        segment(c, x - 26f, y + 8f, x - 48f, y - 22f, s.skin, 17f)
        dot(c, x, y + 2f, 12f, 0xFFD6336C.toInt())
    }

    private fun abs2(v: Float): Float = if (v < 0f) -v else v

    private fun drawBackArms(c: Canvas, id: String, s: Style) {
        when (id) {
            "ganesh" -> {
                arm(c, s, -1, -520f, -285f, -470f, -300f, -590f)
                axe(c, -302f, -590f)
                fist(c, s, -300f, -590f)
                arm(c, s, 1, -520f, 285f, -470f, 300f, -590f)
                lotusBloom(c, 302f, -622f, 0.95f)
                fist(c, s, 300f, -590f)
            }
            "ram" -> {
                for (k in -1..1) {
                    val tx = 214f + k * 30f
                    segment(c, 196f + k * 14f, -640f, tx + 26f, -752f, 0xFF8A5A24.toInt(), 9f)
                    petal(c, tx + 26f, -752f, 14f, 50f, 22f, red)
                }
                segment(c, 130f, -470f, 200f, -640f, 0xFF6B2A14.toInt(), 78f)
                segment(c, 130f, -470f, 200f, -640f, 0xFF9C4A20.toInt(), 60f)
                segment(c, 172f, -628f, 230f, -604f, gold, 16f)
                segment(c, 142f, -556f, 198f, -532f, gold, 10f)
            }
            "narayan" -> {
                arm(c, s, -1, -520f, -290f, -480f, -305f, -620f)
                chakra(c, -305f, -712f)
                fist(c, s, -305f, -620f)
                arm(c, s, 1, -520f, 290f, -480f, 305f, -620f)
                shankh(c, 312f, -700f, 1f)
                fist(c, s, 305f, -620f)
            }
            "durga" -> {
                arm(c, s, -1, -530f, -270f, -590f, -285f, -720f)
                chakra(c, -285f, -800f)
                fist(c, s, -285f, -720f)
                arm(c, s, 1, -530f, 270f, -590f, 285f, -720f)
                shankh(c, 292f, -790f, 0.85f)
                fist(c, s, 285f, -720f)
                arm(c, s, -1, -505f, -325f, -500f, -385f, -590f)
                sword(c, -390f, -590f)
                fist(c, s, -385f, -590f)
                arm(c, s, 1, -505f, 325f, -500f, 385f, -590f)
                bow(c, 390f, -590f, 0.7f)
                fist(c, s, 385f, -590f)
                arm(c, s, 1, -480f, 320f, -390f, 405f, -420f)
                lotusBloom(c, 412f, -445f, 0.8f)
                fist(c, s, 405f, -420f)
                arm(c, s, -1, -480f, -320f, -390f, -405f, -420f)
                gada(c, -415f, -420f, 0.62f)
                fist(c, s, -405f, -420f)
            }
            "lakshmi" -> {
                arm(c, s, -1, -520f, -275f, -460f, -285f, -585f)
                lotusBloom(c, -288f, -622f, 1.05f)
                fist(c, s, -285f, -585f)
                arm(c, s, 1, -520f, 275f, -460f, 285f, -585f)
                lotusBloom(c, 288f, -622f, 1.05f)
                fist(c, s, 285f, -585f)
            }
            "saraswati" -> {
                arm(c, s, -1, -520f, -285f, -480f, -290f, -600f)
                // japa mala
                for (i in 0 until 16) {
                    val a = i * 0.3927f
                    dot(c, -296f + kotlin.math.cos(a) * 36f, -552f + kotlin.math.sin(a) * 52f, 9f, 0xFF8A4B28.toInt())
                }
                fist(c, s, -290f, -600f)
                arm(c, s, 1, -520f, 285f, -480f, 292f, -600f)
                fill.color = 0xFF8A2F2F.toInt()
                rect.set(248f, -674f, 352f, -590f)
                c.drawRoundRect(rect, 8f, 8f, fill)
                fill.color = 0xFFF7E9C4.toInt()
                c.drawRect(258f, -664f, 342f, -602f, fill)
                for (k in 0..3) segment(c, 268f, -652f + k * 13f, 332f, -652f + k * 13f, 0xFF7A5A2A.toInt(), 3f)
                fist(c, s, 292f, -600f)
            }
        }
    }

    private fun drawFrontArms(c: Canvas, id: String, s: Style) {
        when (id) {
            "ganesh" -> {
                arm(c, s, 1, -500f, 242f, -370f, 196f, -418f)
                blessingPalm(c, s, 196f, -430f)
                arm(c, s, -1, -500f, -250f, -355f, -175f, -300f)
                oval(c, -238f, -318f, -112f, -270f, gold)
                modak(c, -200f, -322f, 0.62f)
                modak(c, -152f, -324f, 0.62f)
                modak(c, -176f, -350f, 0.62f)
                fist(c, s, -176f, -282f)
            }
            "shiv" -> {
                trishul(c, -300f, -120f, -960f, true)
                arm(c, s, -1, -520f, -255f, -385f, -300f, -440f)
                fist(c, s, -300f, -440f)
                arm(c, s, 1, -510f, 250f, -370f, 205f, -420f)
                blessingPalm(c, s, 205f, -432f)
            }
            "narayan" -> {
                arm(c, s, -1, -500f, -250f, -370f, -230f, -310f)
                gada(c, -262f, -268f, 0.95f)
                fist(c, s, -230f, -310f)
                arm(c, s, 1, -500f, 250f, -370f, 208f, -330f)
                lotusBloom(c, 214f, -356f, 0.95f)
                fist(c, s, 208f, -330f)
            }
            "krishna" -> {
                arm(c, s, -1, -500f, -245f, -420f, -110f, -520f)
                arm(c, s, 1, -500f, 260f, -490f, 150f, -562f)
                segment(c, -170f, -556f, 285f, -602f, 0xFF8A5A24.toInt(), 30f)
                segment(c, -170f, -556f, 285f, -602f, 0xFFE0B45C.toInt(), 20f)
                for (k in 0..5) dot(c, -20f + k * 28f, -571f - k * 2.8f, 5f, ink)
                segment(c, -160f, -558f, -146f, -559f, red, 30f)
                segment(c, 262f, -600f, 278f, -601f, red, 30f)
                curve(c, 280f, -596f, 320f, -540f, 290f, -480f, gold, 8f)
                fist(c, s, -100f, -540f)
                fist(c, s, 150f, -565f)
            }
            "ram" -> {
                bow(c, -312f, -520f, 1.5f)
                arm(c, s, -1, -510f, -262f, -420f, -312f, -500f)
                fist(c, s, -312f, -500f)
                arm(c, s, 1, -510f, 250f, -370f, 205f, -420f)
                blessingPalm(c, s, 205f, -432f)
            }
            "durga" -> {
                trishul(c, -255f, -100f, -690f, false)
                arm(c, s, -1, -500f, -250f, -370f, -255f, -385f)
                fist(c, s, -255f, -385f)
                arm(c, s, 1, -500f, 238f, -370f, 188f, -408f)
                blessingPalm(c, s, 188f, -420f)
            }
            "lakshmi" -> {
                arm(c, s, 1, -500f, 242f, -370f, 190f, -408f)
                blessingPalm(c, s, 190f, -420f)
                arm(c, s, -1, -500f, -250f, -370f, -215f, -320f)
                blessingPalm(c, s, -215f, -322f)
                for (k in 0..8) {
                    val x = -235f + ((k * 37) % 70)
                    val y = -268f + k * 24f
                    dot(c, x, y, 16f, goldDark)
                    dot(c, x, y, 11f, goldLight)
                }
            }
            "hanuman" -> {
                gada(c, -290f, -300f, 1.45f)
                arm(c, s, -1, -510f, -270f, -380f, -288f, -350f)
                fist(c, s, -288f, -350f)
                arm(c, s, 1, -505f, 248f, -370f, 200f, -425f)
                blessingPalm(c, s, 200f, -437f)
            }
            "saraswati" -> {
                // veena across the lap
                segment(c, -250f, -240f, 300f, -520f, 0xFF7A3E12.toInt(), 54f)
                segment(c, -250f, -240f, 300f, -520f, 0xFFB86A22.toInt(), 34f)
                dot(c, -252f, -238f, 92f, 0xFF8A4A16.toInt())
                dot(c, -252f, -238f, 70f, 0xFFC97A2B.toInt())
                c.drawCircle(-252f, -238f, 46f, stroke(goldLight, 8f))
                dot(c, 262f, -500f, 52f, 0xFF8A4A16.toInt())
                dot(c, 262f, -500f, 34f, 0xFFC97A2B.toInt())
                for (k in -1..1) segment(c, -250f, -238f + k * 14f, 322f, -532f + k * 8f, goldLight, 3f)
                arm(c, s, -1, -500f, -255f, -365f, -130f, -305f)
                fist(c, s, -130f, -305f)
                arm(c, s, 1, -500f, 262f, -390f, 165f, -450f)
                fist(c, s, 165f, -450f)
            }
        }
    }

    private fun modak(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset()
        path.moveTo(x, y - 46f * s)
        path.cubicTo(x + 12f * s, y - 20f * s, x + 44f * s, y - 12f * s, x + 38f * s, y + 14f * s)
        path.quadTo(x, y + 40f * s, x - 38f * s, y + 14f * s)
        path.cubicTo(x - 44f * s, y - 12f * s, x - 12f * s, y - 20f * s, x, y - 46f * s)
        path.close()
        filled(c, 0xFFFFF0C2.toInt(), 0xFFC9973A.toInt())
        for (k in -1..1) curve(c, x, y - 40f * s, x + k * 24f * s, y - 8f * s, x + k * 22f * s, y + 20f * s, 0xFFC9973A.toInt(), 3f)
    }

    private fun trishul(c: Canvas, x: Float, bottom: Float, top: Float, damru: Boolean) {
        segment(c, x, bottom, x, top + 120f, goldDark, 22f)
        segment(c, x, bottom, x, top + 120f, gold, 12f)
        curve(c, x - 76f, top + 20f, x - 80f, top + 130f, x, top + 124f, gold, 20f)
        curve(c, x + 76f, top + 20f, x + 80f, top + 130f, x, top + 124f, gold, 20f)
        petal(c, x, top + 122f, 0f, 140f, 30f, goldLight)
        dot(c, x, top + 130f, 22f, red)
        if (damru) {
            val y = top + 210f
            path.reset()
            path.moveTo(x - 46f, y - 34f)
            path.lineTo(x + 46f, y - 34f)
            path.lineTo(x - 46f, y + 34f)
            path.lineTo(x + 46f, y + 34f)
            path.close()
            filled(c, 0xFF8A3A20.toInt(), gold)
            curve(c, x + 10f, y, x + 80f, y + 20f, x + 66f, y + 76f, red, 7f)
        }
    }

    private fun chakra(c: Canvas, x: Float, y: Float) {
        for (i in 0 until 12) petal(c, x, y, i * 30f, 74f, 17f, goldLight)
        c.drawCircle(x, y, 50f, stroke(gold, 16f))
        for (i in 0 until 8) {
            val a = i * 0.7854f
            segment(c, x, y, x + kotlin.math.cos(a) * 46f, y + kotlin.math.sin(a) * 46f, goldDark, 6f)
        }
        dot(c, x, y, 15f, red)
    }

    private fun shankh(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset()
        path.moveTo(x - 10f * s, y - 70f * s)
        path.cubicTo(x + 62f * s, y - 56f * s, x + 62f * s, y + 30f * s, x + 4f * s, y + 66f * s)
        path.cubicTo(x - 30f * s, y + 40f * s, x - 56f * s, y + 6f * s, x - 46f * s, y - 26f * s)
        path.close()
        filled(c, white, 0xFFC9B48C.toInt())
        for (k in 0..3) curve(c, x - 34f * s, y - 28f * s + k * 20f * s, x + 4f * s, y - 44f * s + k * 22f * s, x + 38f * s, y - 22f * s + k * 18f * s, 0xFFC9B48C.toInt(), 5f)
    }

    private fun gada(c: Canvas, x: Float, y: Float, s: Float) {
        segment(c, x, y - 110f * s, x, y + 130f * s, goldDark, 30f * s)
        dot(c, x, y + 136f * s, 20f * s, gold)
        dot(c, x, y - 168f * s, 74f * s, goldDark)
        dot(c, x, y - 168f * s, 62f * s, gold)
        for (k in -2..2) curve(c, x + k * 12f * s, y - 228f * s, x + k * 34f * s, y - 168f * s, x + k * 12f * s, y - 108f * s, goldDark, 5f)
        dot(c, x - 22f * s, y - 192f * s, 14f * s, goldLight)
        petal(c, x, y - 236f * s, 0f, 40f * s, 18f * s, goldLight)
    }

    private fun sword(c: Canvas, x: Float, y: Float) {
        path.reset()
        path.moveTo(x - 17f, y - 20f)
        path.lineTo(x - 20f, y - 210f)
        path.lineTo(x + 4f, y - 250f)
        path.lineTo(x + 17f, y - 20f)
        path.close()
        filled(c, 0xFFDCE7F2.toInt(), 0xFF8798AC.toInt())
        segment(c, x - 38f, y - 22f, x + 38f, y - 22f, gold, 16f)
        segment(c, x, y, x, y + 48f, goldDark, 18f)
    }

    private fun bow(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset()
        path.moveTo(x + 40f * s, y - 250f * s)
        path.cubicTo(x - 80f * s, y - 180f * s, x - 20f * s, y - 70f * s, x, y)
        path.cubicTo(x - 20f * s, y + 70f * s, x - 80f * s, y + 180f * s, x + 40f * s, y + 250f * s)
        c.drawPath(path, stroke(0xFF8A5A24.toInt(), 24f))
        c.drawPath(path, stroke(gold, 10f))
        segment(c, x + 40f * s, y - 250f * s, x + 40f * s, y + 250f * s, goldLight, 3f)
    }

    private fun axe(c: Canvas, x: Float, y: Float) {
        segment(c, x, y + 30f, x, y - 150f, 0xFF8A5A24.toInt(), 18f)
        path.reset()
        path.moveTo(x, y - 148f)
        path.quadTo(x - 90f, y - 170f, x - 78f, y - 76f)
        path.quadTo(x - 48f, y - 112f, x, y - 100f)
        path.close()
        filled(c, 0xFFDCE7F2.toInt(), 0xFF8798AC.toInt())
        dot(c, x, y - 154f, 13f, gold)
    }
}
