package com.orbi.pet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import java.util.Calendar
import kotlin.math.sin

/** Calm, enclosed Garbhagriha scene. Static artwork is decoded once and reused. */
class OrbiTempleRenderer(context: Context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val atlas: Bitmap? = try { context.assets.open("orbi/deities/devotional_atlas.png").use { BitmapFactory.decodeStream(it) } } catch (_: Exception) { null }
    private var diyasLit = true
    private var flowerPulse = 0f
    private var bellSwing = 0f
    fun routine(hour: Int, minute: Int, override: String): String = when (override) {
        "morning" -> "morning"
        "prasad" -> "prasad"
        "evening" -> "evening"
        "shayan" -> "shayan"
        else -> when {
            hour == 5 || (hour == 6 && minute < 30) -> "morning"
            hour == 12 || (hour == 13 && minute < 30) -> "prasad"
            (hour == 18 && minute >= 30) || hour == 19 -> "evening"
            hour == 20 || (hour == 21 && minute == 0) -> "shayan"
            else -> "darshan"
        }
    }

    fun draw(canvas: Canvas, w: Float, h: Float, deityIndex: Int, weather: String, routine: String, soundOn: Boolean, timeLabel: String) {
        val localHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val night = localHour >= 20 || localHour < 5
        val dawn = localHour in 5..7
        val sunset = localHour in 17..19
        // Enclosed stone chamber and warm ceiling.
        canvas.drawColor(Color.rgb(20, 14, 17))
        paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.rgb(48, 31, 29), Color.rgb(18, 16, 23), Color.rgb(49, 34, 27)), null, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint); paint.shader = null

        // Rear jharokha, behind the sanctum, showing live sky and weather.
        val win = RectF(w * .29f, h * .12f, w * .71f, h * .51f)
        paint.color = Color.rgb(94, 57, 42); canvas.drawRoundRect(RectF(win.left - 12, win.top - 12, win.right + 12, win.bottom + 12), 22f, 22f, paint)
        val skyTop = when { night -> Color.rgb(22, 34, 66); dawn -> Color.rgb(255, 174, 105); sunset -> Color.rgb(201, 105, 76); else -> Color.rgb(104, 164, 191) }
        val skyBottom = if (night) Color.rgb(69, 72, 108) else if (dawn || sunset) Color.rgb(255, 214, 157) else Color.rgb(190, 220, 225)
        paint.shader = android.graphics.LinearGradient(0f, win.top, 0f, win.bottom, skyTop, skyBottom, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(win, paint); paint.shader = null
        paint.color = if (night) Color.argb(150, 239, 238, 221) else Color.argb(105, 255, 239, 196)
        canvas.drawCircle(w * .50f, h * .29f, w * .055f, paint)
        if (weather == "cloudy" || weather == "rain" || weather == "storm" || weather == "fog") {
            paint.color = Color.argb(if (weather == "fog") 95 else 155, 190, 199, 207)
            canvas.drawCircle(w * .40f, h * .30f, w * .045f, paint)
            canvas.drawCircle(w * .46f, h * .275f, w * .055f, paint)
            canvas.drawCircle(w * .52f, h * .30f, w * .043f, paint)
            canvas.drawRoundRect(RectF(w * .37f, h * .30f, w * .55f, h * .34f), 12f, 12f, paint)
        }
        if (weather == "rain" || weather == "storm") {
            paint.color = Color.argb(125, 202, 224, 244); paint.strokeWidth = 2f
            for (i in 0..13) { val x = win.left + (i * 31f % win.width()); canvas.drawLine(x, win.top + (i * 17f % win.height()), x - 7f, win.top + (i * 17f % win.height()) + 18f, paint) }
        } else if (weather == "snow" || weather == "fog") {
            paint.color = Color.argb(95, 245, 245, 255)
            for (i in 0..10) canvas.drawCircle(win.left + (i * 29f % win.width()), win.top + (i * 23f % win.height()), 2.4f, paint)
        }
        // Carved pillars and arch frame.
        paint.color = Color.rgb(112, 72, 51)
        canvas.drawRoundRect(RectF(w * .055f, h * .08f, w * .17f, h * .88f), 10f, 10f, paint)
        canvas.drawRoundRect(RectF(w * .83f, h * .08f, w * .945f, h * .88f), 10f, 10f, paint)
        paint.color = Color.rgb(190, 139, 82); paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f
        canvas.drawArc(RectF(w * .10f, h * .02f, w * .90f, h * .58f), 180f, 180f, false, paint); paint.style = Paint.Style.FILL
        for (i in 0..5) {
            val y = h * (.18f + i * .115f)
            paint.color = if (i % 2 == 0) Color.rgb(155, 105, 66) else Color.rgb(83, 54, 43)
            canvas.drawRect(w * .065f, y, w * .16f, y + 7f, paint); canvas.drawRect(w * .84f, y, w * .935f, y + 7f, paint)
        }
        // Toran and brass bells.
        paint.color = Color.rgb(196, 139, 50); paint.strokeWidth = 3f
        val toran = Path().apply { moveTo(w * .17f, h * .105f); quadTo(w * .5f, h * .24f, w * .83f, h * .105f) }
        canvas.drawPath(toran, paint)
        for (i in 0..8) { val x = w * (.19f + i * .077f); paint.color = if (i % 2 == 0) Color.rgb(190, 55, 43) else Color.rgb(54, 123, 68); canvas.drawCircle(x, h * (.12f + (1f - kotlin.math.abs(i - 4) / 4f) * .045f), 5f, paint) }
        for (i in 0..2) { val x = w * (.24f + i * .26f); val sway = sin(bellSwing + i) * 4f; paint.color = Color.rgb(224, 174, 75); canvas.drawOval(RectF(x - 7f + sway, h * .10f, x + 7f + sway, h * .145f), paint); canvas.drawLine(x + sway, h * .14f, x + sway, h * .17f, paint) }
        bellSwing *= .92f
        // Raised sanctum plinth.
        paint.color = Color.rgb(95, 54, 42); canvas.drawRoundRect(RectF(w * .22f, h * .69f, w * .78f, h * .88f), 14f, 14f, paint)
        paint.color = Color.rgb(202, 151, 78); paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; canvas.drawRoundRect(RectF(w * .235f, h * .705f, w * .765f, h * .87f), 10f, 10f, paint); paint.style = Paint.Style.FILL
        // Individual devotional artwork crop from 4x3 atlas.
        val idx = deityIndex.coerceIn(0, 11); val src = atlas
        if (src != null) {
            val cw = src.width / 4; val ch = src.height / 3
            val source = Rect((idx % 4) * cw, (idx / 4) * ch, (idx % 4 + 1) * cw, (idx / 4 + 1) * ch)
            val dest = RectF(w * .32f, h * .29f, w * .68f, h * .72f)
            paint.color = Color.WHITE; canvas.drawBitmap(src, source, dest, paint)
        } else {
            paint.color = Color.rgb(255, 211, 130); canvas.drawCircle(w * .5f, h * .49f, w * .12f, paint)
        }
        // Reflective temple floor.
        paint.shader = android.graphics.LinearGradient(0f, h * .88f, 0f, h, intArrayOf(Color.rgb(92, 65, 53), Color.rgb(27, 25, 32)), null, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .88f, w, h, paint); paint.shader = null
        paint.color = Color.argb(45, 255, 220, 150); canvas.drawOval(RectF(w * .24f, h * .91f, w * .76f, h * .98f), paint)
        // Floor diyas (tap to light / relight).
        for (i in 0..2) {
            val x = w * (.30f + i * .20f); val y = h * .91f
            if (diyasLit) { paint.color = Color.argb(80, 255, 170, 45); canvas.drawCircle(x, y - 8f, 17f, paint) }
            paint.color = Color.rgb(209, 148, 57); canvas.drawOval(RectF(x - 10f, y - 5f, x + 10f, y + 5f), paint)
            paint.color = if (diyasLit) Color.rgb(255, 218, 115) else Color.rgb(104, 84, 65); canvas.drawOval(RectF(x - 3f, y - 16f, x + 3f, y - 3f), paint)
        }
        if (routine == "morning" || routine == "evening" || flowerPulse > 0.01f) {
            paint.color = Color.argb(190, 255, 205, 105)
            for (i in 0..15) {
                val x = w * (.22f + (i % 8) * .08f)
                val y = h * (.58f + ((i * 7) % 11) * .025f) + sin(i.toFloat() + flowerPulse) * 5f
                canvas.drawCircle(x + sin(i.toFloat() + flowerPulse) * 5f, y, 2.4f, paint)
            }
            flowerPulse = if (routine == "morning" || routine == "evening") flowerPulse + .025f else flowerPulse * .985f
        }
        // Discreet wallpaper controls; no automatic sound.
        val pill = RectF(w * .60f, h * .945f, w * .96f, h * .99f)
        paint.color = Color.argb(220, 27, 31, 43); canvas.drawRoundRect(pill, 18f, 18f, paint)
        paint.color = Color.rgb(255, 222, 164); paint.textSize = h * .022f; paint.textAlign = Paint.Align.CENTER
        canvas.drawText(if (soundOn) "🔔 Sound ON · Tap to OFF" else "🔕 Aarti Sound OFF · Tap to listen", pill.centerX(), pill.centerY() + paint.textSize * .34f, paint)
        paint.textAlign = Paint.Align.LEFT; paint.textSize = h * .026f; paint.color = Color.rgb(255, 224, 172)
        canvas.drawText(when (routine) { "morning" -> "प्रातः आरती"; "prasad" -> "प्रसाद समय"; "evening" -> "संध्या आरती"; "shayan" -> "शयन दर्शन"; else -> "शांत दर्शन" }, w * .06f, h * .965f, paint)
        paint.textSize = h * .018f; paint.color = Color.rgb(226, 204, 170); canvas.drawText(timeLabel, w * .06f, h * .99f, paint)
    }

    /** Returns sound, diya, bell, flowers or null. */
    fun handleTap(x: Float, y: Float, w: Float, h: Float): String? {
        if (x > w * .58f && y > h * .92f) return "sound"
        if (y < h * .20f && x in (w * .12f)..(w * .88f)) { bellSwing = 1.1f; return "bell" }
        if (y > h * .84f && x < w * .58f) { diyasLit = !diyasLit; return "diya" }
        flowerPulse += 2f; return "flowers"
    }

    fun release() { atlas?.recycle() }
}
