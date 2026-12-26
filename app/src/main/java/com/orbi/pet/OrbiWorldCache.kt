package com.orbi.pet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.min
import kotlin.random.Random

/**
 * Pre-renders static 3-layer parallax scenery (3D City, Summer Beach, Ocean Reef)
 * into offscreen Bitmaps so every frame only performs ultra-cheap GPU drawBitmap blits.
 * Greatly lowers CPU/GPU load and prevents phone heating during 60-120Hz rendering.
 */
class OrbiWorldCache {

    var farBitmap: Bitmap? = null
        private set
    var midBitmap: Bitmap? = null
        private set
    var nearBitmap: Bitmap? = null
        private set

    private var cachedKey = ""
    private var cachedW = 0
    private var cachedH = 0

    // Slight horizontal overscan so parallax shifting never exposes empty edges
    var overscanPx = 0f
        private set

    fun ensureWorld(worldKey: String, skyKey: String, season: String, screenW: Int, screenH: Int) {
        if (screenW <= 0 || screenH <= 0) return
        val fullKey = "$worldKey|$skyKey|$season|${screenW}x$screenH"
        if (fullKey == cachedKey && farBitmap != null && midBitmap != null && nearBitmap != null) {
            return
        }

        release()

        // Clamp offscreen scale gently for huge tablets (keeps RAM light & blits fast)
        val scale = if (screenW > 1280) 1280f / screenW.toFloat() else 1.0f
        val bmpW = (screenW * scale * 1.12f).toInt().coerceAtLeast(64)
        val bmpH = (screenH * scale).toInt().coerceAtLeast(64)
        overscanPx = screenW * 0.06f

        try {
            farBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            midBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            nearBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)

            val cFar = Canvas(farBitmap!!)
            val cMid = Canvas(midBitmap!!)
            val cNear = Canvas(nearBitmap!!)

            when (worldKey) {
                "beach" -> {
                    renderBeachFar(cFar, bmpW.toFloat(), bmpH.toFloat(), skyKey)
                    renderBeachMid(cMid, bmpW.toFloat(), bmpH.toFloat(), skyKey)
                    renderBeachNear(cNear, bmpW.toFloat(), bmpH.toFloat(), skyKey)
                }
                "ocean" -> {
                    renderOceanFar(cFar, bmpW.toFloat(), bmpH.toFloat())
                    renderOceanMid(cMid, bmpW.toFloat(), bmpH.toFloat())
                    renderOceanNear(cNear, bmpW.toFloat(), bmpH.toFloat())
                }
                else -> {
                    renderCityFar(cFar, bmpW.toFloat(), bmpH.toFloat(), skyKey, season)
                    renderCityMid(cMid, bmpW.toFloat(), bmpH.toFloat(), skyKey, season)
                    renderCityNear(cNear, bmpW.toFloat(), bmpH.toFloat(), skyKey, season)
                }
            }

            cachedKey = fullKey
            cachedW = screenW
            cachedH = screenH
        } catch (_: OutOfMemoryError) {
            release()
        }
    }

    private fun isDarkSky(skyKey: String): Boolean =
        skyKey == "night" || skyKey == "aurora" || skyKey == "sunset"

    // ===================== 3-LAYER 3D PARALLAX CITY =====================

    private fun renderCityFar(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val rng = Random(101)

        // Atmospheric horizon mist glow reaching high behind the city
        val mistColor = when {
            skyKey == "night" -> 0x423A66B8
            skyKey == "aurora" -> 0x422DD4BF
            skyKey == "sunset" -> 0x62FF9A6C
            skyKey == "sunrise" -> 0x62FFD080
            skyKey == "pastel" -> 0x55FFFFFF
            season == "winter" -> 0x55E2E8F0
            else -> 0x44FFFFFF
        }
        paint.shader = LinearGradient(
            0f, H * 0.48f, 0f, H * 0.90f,
            intArrayOf(0x00000000, mistColor, 0x00000000),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, H * 0.48f, W, H * 0.92f, paint)
        paint.shader = null

        val baseColor = when {
            dark && skyKey == "aurora" -> 0xFF0E2C3E.toInt()
            dark && skyKey == "sunset" -> 0xFF3E1D4C.toInt()
            dark -> 0xFF101D40.toInt()
            skyKey == "sunrise" -> 0xFF9E6B7B.toInt()
            skyKey == "pastel" -> 0xFF8C92C4.toInt()
            else -> 0xFF4778A8.toInt()
        }

        // Far tall skyscrapers (subtle haze + spires)
        var x = 0f
        while (x < W) {
            val bw = W * (0.045f + rng.nextFloat() * 0.055f)
            val bh = H * (0.20f + rng.nextFloat() * 0.22f)
            val topY = H - bh
            paint.color = baseColor
            paint.alpha = if (dark) 185 else 135
            canvas.drawRect(x, topY, x + bw + 1f, H, paint)

            // Side 3D bevel hint
            paint.color = Color.WHITE
            paint.alpha = if (dark) 18 else 26
            canvas.drawRect(x, topY, x + bw * 0.18f, H, paint)

            if (rng.nextFloat() > 0.55f) {
                paint.color = baseColor
                paint.alpha = if (dark) 170 else 120
                canvas.drawRect(x + bw * 0.46f, topY - H * 0.045f, x + bw * 0.52f, topY, paint)
            }
            x += bw * 0.88f
        }
    }

    private fun renderCityMid(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val rng = Random(207)

        val frontColor = when {
            dark && skyKey == "aurora" -> 0xFF0A2030.toInt()
            dark && skyKey == "sunset" -> 0xFF281236.toInt()
            dark -> 0xFF0B1430.toInt()
            skyKey == "sunrise" -> 0xFF6B4863.toInt()
            skyKey == "pastel" -> 0xFF6A6EA3.toInt()
            else -> 0xFF2E5885.toInt()
        }
        val sideColor = when {
            dark && skyKey == "aurora" -> 0xFF143C50.toInt()
            dark && skyKey == "sunset" -> 0xFF47214F.toInt()
            dark -> 0xFF162859.toInt()
            skyKey == "sunrise" -> 0xFF9C697A.toInt()
            skyKey == "pastel" -> 0xFF9699C9.toInt()
            else -> 0xFF4E82B3.toInt()
        }
        val roofColor = when {
            season == "winter" -> 0xE8E6EEF8.toInt()
            dark -> 0xFF1E3266.toInt()
            else -> 0xFF6996C4.toInt()
        }

        val winLitColor = when {
            dark && skyKey == "aurora" -> 0xFF7FFFD4.toInt()
            dark -> 0xFFFFDF8A.toInt()
            skyKey == "sunrise" -> 0xFFFFE5B8.toInt()
            else -> 0xB8CBE8FF.toInt()
        }

        var x = -W * 0.02f
        val path = Path()
        while (x < W) {
            val fw = W * (0.068f + rng.nextFloat() * 0.068f)
            val depth = fw * 0.28f
            val bh = H * (0.14f + rng.nextFloat() * 0.21f)
            val topY = H - bh

            // Front face
            paint.color = frontColor
            canvas.drawRect(x, topY, x + fw, H, paint)

            // 3D extruded angled right side wall!
            paint.color = sideColor
            path.reset()
            path.moveTo(x + fw, topY)
            path.lineTo(x + fw + depth, topY + depth * 0.35f)
            path.lineTo(x + fw + depth, H)
            path.lineTo(x + fw, H)
            path.close()
            canvas.drawPath(path, paint)

            // 3D slanted roof lip / snow cap in winter
            paint.color = roofColor
            path.reset()
            path.moveTo(x - 2f, topY)
            path.lineTo(x + fw + 1f, topY)
            path.lineTo(x + fw + depth, topY + depth * 0.35f)
            path.lineTo(x + depth * 0.2f, topY + depth * 0.35f)
            path.close()
            canvas.drawPath(path, paint)

            // Rooftop penthouse box for architectural depth
            if (rng.nextFloat() > 0.45f) {
                paint.color = frontColor
                val pw = fw * 0.45f
                val ph = H * 0.026f
                canvas.drawRect(x + fw * 0.22f, topY - ph, x + fw * 0.22f + pw, topY, paint)
                paint.color = sideColor
                canvas.drawRect(x + fw * 0.22f + pw, topY - ph, x + fw * 0.22f + pw + depth * 0.45f, topY, paint)
            }

            // Crisp architectural window grid on front face
            val cols = 3 + rng.nextInt(2)
            val rows = (bh / (H * 0.028f)).toInt().coerceIn(3, 12)
            val padX = fw * 0.14f
            val cellW = (fw - padX * 2f) / cols.toFloat()
            val winW = (cellW * 0.54f).coerceAtLeast(3f)
            val winH = (H * 0.012f).coerceAtLeast(4f)

            for (row in 0 until rows) {
                val wy = topY + H * 0.022f + row * (H * 0.025f)
                if (wy + winH > H - H * 0.06f) break
                for (col in 0 until cols) {
                    val lit = if (dark) rng.nextFloat() > 0.42f else rng.nextFloat() > 0.25f
                    if (lit) {
                        paint.color = winLitColor
                        paint.alpha = if (dark) 125 + rng.nextInt(95) else 70 + rng.nextInt(55)
                        val wx = x + padX + col * cellW
                        canvas.drawRect(wx, wy, wx + winW, wy + winH, paint)
                    }
                }
            }
            paint.alpha = 255
            x += fw + depth * 0.72f + W * (0.008f + rng.nextFloat() * 0.018f)
        }
    }

    private fun renderCityNear(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val rng = Random(309)

        val frontColor = when {
            dark -> 0xFF060B1A.toInt()
            skyKey == "sunrise" -> 0xFF472D44.toInt()
            skyKey == "pastel" -> 0xFF494D7D.toInt()
            else -> 0xFF1D3A5C.toInt()
        }
        val sideColor = when {
            dark -> 0xFF0D1938.toInt()
            skyKey == "sunrise" -> 0xFF6B4563.toInt()
            else -> 0xFF2E5480.toInt()
        }
        val glowCol = when {
            skyKey == "aurora" -> 0x5534D399
            skyKey == "sunset" -> 0x62FF8E6E
            skyKey == "sunrise" -> 0x55FFD480
            dark -> 0x4E38BDF8
            else -> 0x30FFFFFF
        }

        // Warm glowing street-level base bounce
        paint.shader = LinearGradient(
            0f, H * 0.78f, 0f, H,
            intArrayOf(0x00000000, glowCol),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, H * 0.78f, W, H, paint)
        paint.shader = null

        var x = 0f
        val path = Path()
        while (x < W) {
            val fw = W * (0.085f + rng.nextFloat() * 0.085f)
            val depth = fw * 0.24f
            val bh = H * (0.09f + rng.nextFloat() * 0.11f)
            val topY = H - bh

            paint.color = frontColor
            canvas.drawRect(x, topY, x + fw, H, paint)

            paint.color = sideColor
            path.reset()
            path.moveTo(x + fw, topY)
            path.lineTo(x + fw + depth, topY + depth * 0.3f)
            path.lineTo(x + fw + depth, H)
            path.lineTo(x + fw, H)
            path.close()
            canvas.drawPath(path, paint)

            if (season == "winter") {
                paint.color = 0xE8F1F5F9.toInt()
                canvas.drawRoundRect(RectF(x - 2f, topY - 4f, x + fw + depth * 0.9f, topY + 6f), 4f, 4f, paint)
            }

            // Soft bokeh storefront / warm glowing windows at lower edge
            if (dark) {
                for (i in 0..2) {
                    val wx = x + fw * (0.20f + i * 0.27f)
                    val wy = topY + bh * 0.32f
                    paint.color = if (i % 2 == 0) 0x99FFE082.toInt() else 0x807DD3FC.toInt()
                    canvas.drawRoundRect(RectF(wx, wy, wx + fw * 0.16f, wy + H * 0.018f), 3f, 3f, paint)
                }
                // Warm streetlamp halo along the ground plane
                val lampX = x + fw + depth * 0.5f
                val lampY = H - H * 0.03f
                paint.shader = RadialGradient(
                    lampX, lampY, H * 0.055f,
                    intArrayOf(0x66FFE49E, 0x00FFE49E),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(lampX, lampY, H * 0.055f, paint)
                paint.shader = null
            }

            x += fw + depth * 0.65f + W * (0.018f + rng.nextFloat() * 0.025f)
        }

        // Solid dark sleek ground promenade strip where full-body pets walk!
        val groundTop = H * 0.92f
        paint.shader = LinearGradient(
            0f, groundTop, 0f, H,
            intArrayOf(frontColor, 0xFF040712.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, groundTop, W, H, paint)
        paint.shader = null
    }

    // ===================== SUMMER BEACH WORLD =====================

    private fun renderBeachFar(canvas: Canvas, W: Float, H: Float, skyKey: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val seaTop = H * 0.62f

        // Distant coastal island headlands
        val islandCol = if (dark) 0xFF142848.toInt() else 0xFF3E7FA3.toInt()
        paint.color = islandCol
        val p = Path()
        p.moveTo(0f, seaTop)
        p.cubicTo(W * 0.14f, seaTop - H * 0.08f, W * 0.28f, seaTop - H * 0.03f, W * 0.42f, seaTop)
        p.cubicTo(W * 0.64f, seaTop - H * 0.05f, W * 0.80f, seaTop - H * 0.10f, W, seaTop - H * 0.02f)
        p.lineTo(W, seaTop + 8f)
        p.lineTo(0f, seaTop + 8f)
        p.close()
        canvas.drawPath(p, paint)

        // Shimmering ocean plane
        paint.shader = LinearGradient(
            0f, seaTop, 0f, H * 0.85f,
            if (dark) intArrayOf(0xFF0B2545.toInt(), 0xFF0F4C75.toInt())
            else intArrayOf(0xFF0096C7.toInt(), 0xFF48CAE4.toInt(), 0xFF90E0EF.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, seaTop, W, H * 0.88f, paint)
        paint.shader = null
    }

    private fun renderBeachMid(canvas: Canvas, W: Float, H: Float, skyKey: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val sandTop = H * 0.78f

        // Gentle surf foam curves
        paint.color = if (dark) 0x60A5F3FC else 0xA8FFFFFF.toInt()
        val foam = Path()
        foam.moveTo(0f, sandTop + H * 0.01f)
        foam.cubicTo(W * 0.25f, sandTop - H * 0.025f, W * 0.55f, sandTop + H * 0.03f, W, sandTop - H * 0.01f)
        foam.lineTo(W, H)
        foam.lineTo(0f, H)
        foam.close()
        canvas.drawPath(foam, paint)

        // Golden contoured sand beach where pets walk!
        paint.shader = LinearGradient(
            0f, sandTop, 0f, H,
            if (dark) intArrayOf(0xFF6B533B.toInt(), 0xFF3E2D1E.toInt())
            else intArrayOf(0xFFFFE59E.toInt(), 0xFFF4C56D.toInt(), 0xFFD99A44.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        val dune = Path()
        dune.moveTo(0f, sandTop + H * 0.025f)
        dune.cubicTo(W * 0.30f, sandTop - H * 0.012f, W * 0.70f, sandTop + H * 0.042f, W, sandTop + H * 0.008f)
        dune.lineTo(W, H)
        dune.lineTo(0f, H)
        dune.close()
        canvas.drawPath(dune, paint)
        paint.shader = null
    }

    private fun renderBeachNear(canvas: Canvas, W: Float, H: Float, skyKey: String) {
        val dark = isDarkSky(skyKey)
        val trunkCol = if (dark) 0xFF211813.toInt() else 0xFF6D4C34.toInt()
        val leafCol = if (dark) 0xFF0E2B22.toInt() else 0xFF1F7A4D.toInt()

        // Framing palm tree on left edge
        drawPalmTree(canvas, W * 0.06f, H * 0.90f, H * 0.42f, leanRight = true, trunkCol, leafCol)
        // Smaller palm tree on right edge
        drawPalmTree(canvas, W * 0.94f, H * 0.92f, H * 0.34f, leanRight = false, trunkCol, leafCol)
    }

    private fun drawPalmTree(
        canvas: Canvas,
        baseX: Float,
        baseY: Float,
        height: Float,
        leanRight: Boolean,
        trunkCol: Int,
        leafCol: Int
    ) {
        val dir = if (leanRight) 1f else -1f
        val topX = baseX + dir * height * 0.24f
        val topY = baseY - height
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trunkCol
            style = Paint.Style.STROKE
            strokeWidth = height * 0.065f
            strokeCap = Paint.Cap.ROUND
        }
        val trunk = Path().apply {
            moveTo(baseX, baseY)
            quadTo(baseX + dir * height * 0.06f, baseY - height * 0.55f, topX, topY)
        }
        canvas.drawPath(trunk, paint)

        paint.style = Paint.Style.FILL
        paint.color = leafCol
        val angles = floatArrayOf(-155f, -120f, -65f, -20f, 15f, 165f)
        val frond = Path()
        for (a in angles) {
            canvas.save()
            canvas.translate(topX, topY)
            canvas.rotate(a)
            val len = height * 0.34f
            frond.reset()
            frond.moveTo(0f, 0f)
            frond.quadTo(len * 0.45f, -len * 0.22f, len, len * 0.16f)
            frond.quadTo(len * 0.45f, len * 0.08f, 0f, 0f)
            frond.close()
            canvas.drawPath(frond, paint)
            canvas.restore()
        }
    }

    // ===================== OCEAN REEF WORLD =====================

    private fun renderOceanFar(canvas: Canvas, W: Float, H: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Soft sunlit caustic surface rays
        paint.shader = LinearGradient(
            0f, 0f, 0f, H * 0.62f,
            intArrayOf(0x5099F6E4, 0x180EA5E9, 0x000369A1),
            null,
            Shader.TileMode.CLAMP
        )
        val ray = Path()
        for (i in 0..4) {
            val rx = W * (0.08f + i * 0.21f)
            ray.reset()
            ray.moveTo(rx, 0f)
            ray.lineTo(rx + W * 0.09f, 0f)
            ray.lineTo(rx - W * 0.06f, H * 0.62f)
            ray.lineTo(rx - W * 0.14f, H * 0.62f)
            ray.close()
            canvas.drawPath(ray, paint)
        }
        paint.shader = null

        // Distant reef silhouettes
        paint.color = 0x700B3C5D
        val ridge = Path().apply {
            moveTo(0f, H * 0.72f)
            cubicTo(W * 0.22f, H * 0.58f, W * 0.48f, H * 0.78f, W * 0.72f, H * 0.63f)
            cubicTo(W * 0.86f, H * 0.56f, W * 0.94f, H * 0.68f, W, H * 0.64f)
            lineTo(W, H)
            lineTo(0f, H)
            close()
        }
        canvas.drawPath(ridge, paint)
    }

    private fun renderOceanMid(canvas: Canvas, W: Float, H: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Colorful soft coral mounds
        val coralCoords = arrayOf(
            floatArrayOf(0.14f, 0.84f, 0.09f),
            floatArrayOf(0.32f, 0.86f, 0.07f),
            floatArrayOf(0.70f, 0.85f, 0.08f),
            floatArrayOf(0.86f, 0.82f, 0.10f)
        )
        val coralColors = intArrayOf(
            0xFFFB7185.toInt(),
            0xFFA78BFA.toInt(),
            0xFFF59E0B.toInt(),
            0xFFF472B6.toInt()
        )
        for (idx in coralCoords.indices) {
            val c = coralCoords[idx]
            val cx = W * c[0]
            val cy = H * c[1]
            val r = min(W, H) * c[2]
            paint.color = coralColors[idx]
            paint.alpha = 185
            canvas.drawCircle(cx, cy, r, paint)
            canvas.drawCircle(cx - r * 0.6f, cy + r * 0.28f, r * 0.7f, paint)
            canvas.drawCircle(cx + r * 0.62f, cy + r * 0.22f, r * 0.65f, paint)
        }
        paint.alpha = 255
    }

    private fun renderOceanNear(canvas: Canvas, W: Float, H: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, H * 0.83f, 0f, H,
            intArrayOf(0xFF0E4D75.toInt(), 0xFF062942.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        val floor = Path().apply {
            moveTo(0f, H * 0.86f)
            cubicTo(W * 0.30f, H * 0.81f, W * 0.68f, H * 0.90f, W, H * 0.84f)
            lineTo(W, H)
            lineTo(0f, H)
            close()
        }
        canvas.drawPath(floor, paint)
        paint.shader = null
    }

    fun release() {
        farBitmap?.recycle()
        midBitmap?.recycle()
        nearBitmap?.recycle()
        farBitmap = null
        midBitmap = null
        nearBitmap = null
        cachedKey = ""
        cachedW = 0
        cachedH = 0
    }
}
