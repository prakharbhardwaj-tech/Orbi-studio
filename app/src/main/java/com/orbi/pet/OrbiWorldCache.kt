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
 * Lightweight cropped offscreen cache for lower-half scenery.
 * Only renders the vertical band actually occupied by buildings/beach/reef (45-52% of screen height)
 * at modest resolution, cutting RAM & GPU overdraw by ~65% while keeping visuals crisp.
 */
class OrbiWorldCache {

    var farBitmap: Bitmap? = null
        private set
    var midBitmap: Bitmap? = null
        private set
    var nearBitmap: Bitmap? = null
        private set

    var layerTopFrac = 0.50f
        private set
    var overscanPx = 0f
        private set

    private var cachedKey = ""

    fun ensureWorld(worldKey: String, skyKey: String, season: String, uiStyle: String, screenW: Int, screenH: Int) {
        if (screenW <= 0 || screenH <= 0) return
        val maxW = OrbiPerformanceProfile.maxWorldBitmapWidth()
        val fullKey = "$worldKey|$skyKey|$season|$uiStyle|${screenW}x$screenH|$maxW"
        if (fullKey == cachedKey && farBitmap != null && midBitmap != null && nearBitmap != null) {
            return
        }

        release()

        layerTopFrac = when (worldKey) {
            "ocean" -> 0.0f
            "garden" -> 0.48f
            "beach" -> 0.54f
            else -> 0.52f
        }
        val bandH = (screenH * (1f - layerTopFrac)).coerceAtLeast(64f)

        // Cap bitmap width modestly based on Eco/Balanced/Smooth profile for cool temps & Android 8/9 safety
        val scale = (maxW.toFloat() / screenW.toFloat()).coerceAtMost(1.0f)
        val bmpW = (screenW * scale * 1.08f).toInt().coerceAtLeast(64)
        val bmpH = (bandH * scale).toInt().coerceAtLeast(64)
        overscanPx = screenW * 0.04f

        try {
            farBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            midBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            nearBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)

            val cFar = Canvas(farBitmap!!)
            val cMid = Canvas(midBitmap!!)
            val cNear = Canvas(nearBitmap!!)

            val wf = bmpW.toFloat()
            val hf = bmpH.toFloat()

            when (worldKey) {
                "garden" -> {
                    renderGardenFar(cFar, wf, hf, skyKey, season)
                    renderGardenMid(cMid, wf, hf, skyKey, season)
                    renderGardenNear(cNear, wf, hf, skyKey, season)
                }
                "beach" -> {
                    renderBeachFar(cFar, wf, hf, skyKey)
                    renderBeachMid(cMid, wf, hf, skyKey)
                    renderBeachNear(cNear, wf, hf, skyKey)
                }
                "ocean" -> {
                    renderOceanFar(cFar, wf, hf)
                    renderOceanMid(cMid, wf, hf)
                    renderOceanNear(cNear, wf, hf)
                }
                else -> {
                    val sharpModern = (uiStyle == "modern")
                    renderCityFar(cFar, wf, hf, skyKey, season, sharpModern)
                    renderCityMid(cMid, wf, hf, skyKey, season, sharpModern)
                    renderCityNear(cNear, wf, hf, skyKey, season, sharpModern)
                }
            }

            cachedKey = fullKey
        } catch (_: OutOfMemoryError) {
            release()
        }
    }

    private fun isDarkSky(skyKey: String): Boolean =
        skyKey == "night" || skyKey == "aurora" || skyKey == "sunset"

    // ===================== CROPPED 3-LAYER 3D CITY (0.52..1.00 H) =====================

    private fun renderCityFar(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String, modern: Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val rng = Random(101)

        val mistColor = when {
            skyKey == "night" -> if (modern) 0x382563EB else 0x363A66B8
            skyKey == "aurora" -> 0x3E2DD4BF
            skyKey == "sunset" -> 0x52FF9A6C
            skyKey == "sunrise" -> 0x52FFD080
            skyKey == "pastel" -> 0x48FFFFFF
            season == "winter" -> 0x4CE2E8F0
            else -> 0x3AFFFFFF
        }
        paint.shader = LinearGradient(
            0f, 0f, 0f, H * 0.78f,
            intArrayOf(0x00000000, mistColor, 0x00000000),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, W, H * 0.80f, paint)
        paint.shader = null

        val baseColor = when {
            modern && dark -> 0xFF0A1633.toInt()
            dark && skyKey == "aurora" -> 0xFF0E2C3E.toInt()
            dark && skyKey == "sunset" -> 0xFF3E1D4C.toInt()
            dark -> 0xFF101D40.toInt()
            skyKey == "sunrise" -> 0xFF9E6B7B.toInt()
            skyKey == "pastel" -> 0xFF8C92C4.toInt()
            else -> 0xFF4778A8.toInt()
        }

        var x = 0f
        while (x < W) {
            val bw = W * (0.048f + rng.nextFloat() * 0.056f)
            val bh = H * (0.40f + rng.nextFloat() * 0.42f)
            val topY = H - bh
            paint.color = baseColor
            paint.alpha = if (dark) 190 else 135
            canvas.drawRect(x, topY, x + bw + 1f, H, paint)

            paint.color = if (modern && dark) 0xFF38BDF8.toInt() else Color.WHITE
            paint.alpha = if (modern && dark) 26 else (if (dark) 18 else 26)
            canvas.drawRect(x, topY, x + bw * 0.16f, H, paint)

            if (rng.nextFloat() > 0.55f) {
                paint.color = baseColor
                paint.alpha = if (dark) 170 else 120
                canvas.drawRect(x + bw * 0.46f, topY - H * 0.09f, x + bw * 0.52f, topY, paint)
            }
            x += bw * 0.88f
        }
    }

    private fun renderCityMid(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String, modern: Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val rng = Random(207)

        val frontColor = when {
            modern && dark -> 0xFF060E24.toInt()
            dark && skyKey == "aurora" -> 0xFF0A2030.toInt()
            dark && skyKey == "sunset" -> 0xFF281236.toInt()
            dark -> 0xFF0B1430.toInt()
            skyKey == "sunrise" -> 0xFF6B4863.toInt()
            skyKey == "pastel" -> 0xFF6A6EA3.toInt()
            else -> 0xFF2E5885.toInt()
        }
        val sideColor = when {
            modern && dark -> 0xFF10244D.toInt()
            dark && skyKey == "aurora" -> 0xFF143C50.toInt()
            dark && skyKey == "sunset" -> 0xFF47214F.toInt()
            dark -> 0xFF162859.toInt()
            skyKey == "sunrise" -> 0xFF9C697A.toInt()
            skyKey == "pastel" -> 0xFF9699C9.toInt()
            else -> 0xFF4E82B3.toInt()
        }
        val roofColor = when {
            season == "winter" -> 0xE8E6EEF8.toInt()
            modern && dark -> 0xFF1E3A8A.toInt()
            dark -> 0xFF1E3266.toInt()
            else -> 0xFF6996C4.toInt()
        }
        val winLitColor = when {
            modern && dark -> 0xFF67E8F9.toInt()
            dark && skyKey == "aurora" -> 0xFF7FFFD4.toInt()
            dark -> 0xFFFFDF8A.toInt()
            skyKey == "sunrise" -> 0xFFFFE5B8.toInt()
            else -> 0xB8CBE8FF.toInt()
        }

        var x = -W * 0.02f
        val path = Path()
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = if (modern && dark) 0x4438BDF8 else 0x00000000
        }

        while (x < W) {
            val fw = W * (0.072f + rng.nextFloat() * 0.068f)
            val depth = fw * (if (modern) 0.34f else 0.25f)
            val bh = H * (0.28f + rng.nextFloat() * 0.42f)
            val topY = H - bh

            paint.color = frontColor
            canvas.drawRect(x, topY, x + fw, H, paint)

            paint.color = sideColor
            path.reset()
            path.moveTo(x + fw, topY)
            path.lineTo(x + fw + depth, topY + depth * 0.32f)
            path.lineTo(x + fw + depth, H)
            path.lineTo(x + fw, H)
            path.close()
            canvas.drawPath(path, paint)

            paint.color = roofColor
            path.reset()
            path.moveTo(x - 1f, topY)
            path.lineTo(x + fw + 1f, topY)
            path.lineTo(x + fw + depth, topY + depth * 0.32f)
            path.lineTo(x + depth * 0.2f, topY + depth * 0.32f)
            path.close()
            canvas.drawPath(path, paint)

            // Crisp architectural cyan edge highlight in Modern mode!
            if (modern && dark) {
                canvas.drawLine(x + fw, topY, x + fw, H, strokePaint)
                canvas.drawLine(x, topY, x + fw, topY, strokePaint)
            }

            if (rng.nextFloat() > 0.50f) {
                paint.color = frontColor
                val pw = fw * 0.45f
                val ph = H * 0.052f
                canvas.drawRect(x + fw * 0.22f, topY - ph, x + fw * 0.22f + pw, topY, paint)
                paint.color = sideColor
                canvas.drawRect(x + fw * 0.22f + pw, topY - ph, x + fw * 0.22f + pw + depth * 0.45f, topY, paint)
            }

            val cols = 3 + rng.nextInt(2)
            val rows = (bh / (H * 0.062f)).toInt().coerceIn(3, 10)
            val padX = fw * 0.14f
            val cellW = (fw - padX * 2f) / cols.toFloat()
            val winW = (cellW * 0.54f).coerceAtLeast(3f)
            val winH = (H * 0.025f).coerceAtLeast(3.5f)

            for (row in 0 until rows) {
                val wy = topY + H * 0.048f + row * (H * 0.055f)
                if (wy + winH > H - H * 0.12f) break
                for (col in 0 until cols) {
                    val lit = if (dark) rng.nextFloat() > 0.42f else rng.nextFloat() > 0.25f
                    if (lit) {
                        paint.color = winLitColor
                        paint.alpha = if (dark) 120 + rng.nextInt(95) else 70 + rng.nextInt(55)
                        val wx = x + padX + col * cellW
                        canvas.drawRect(wx, wy, wx + winW, wy + winH, paint)
                    }
                }
            }
            paint.alpha = 255
            x += fw + depth * 0.72f + W * (0.01f + rng.nextFloat() * 0.018f)
        }
    }

    private fun renderCityNear(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String, modern: Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val rng = Random(309)

        val frontColor = when {
            modern && dark -> 0xFF040814.toInt()
            dark -> 0xFF060B1A.toInt()
            skyKey == "sunrise" -> 0xFF472D44.toInt()
            skyKey == "pastel" -> 0xFF494D7D.toInt()
            else -> 0xFF1D3A5C.toInt()
        }
        val sideColor = when {
            modern && dark -> 0xFF0B1836.toInt()
            dark -> 0xFF0D1938.toInt()
            skyKey == "sunrise" -> 0xFF6B4563.toInt()
            else -> 0xFF2E5480.toInt()
        }
        val glowCol = when {
            modern && dark -> 0x4E06B6D4
            skyKey == "aurora" -> 0x4D34D399
            skyKey == "sunset" -> 0x58FF8E6E
            skyKey == "sunrise" -> 0x4EFFD480
            dark -> 0x4238BDF8
            else -> 0x28FFFFFF
        }

        paint.shader = LinearGradient(
            0f, H * 0.56f, 0f, H,
            intArrayOf(0x00000000, glowCol),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, H * 0.56f, W, H, paint)
        paint.shader = null

        var x = 0f
        val path = Path()
        while (x < W) {
            val fw = W * (0.088f + rng.nextFloat() * 0.082f)
            val depth = fw * 0.24f
            val bh = H * (0.18f + rng.nextFloat() * 0.22f)
            val topY = H - bh

            paint.color = frontColor
            canvas.drawRect(x, topY, x + fw, H, paint)

            paint.color = sideColor
            path.reset()
            path.moveTo(x + fw, topY)
            path.lineTo(x + fw + depth, topY + depth * 0.28f)
            path.lineTo(x + fw + depth, H)
            path.lineTo(x + fw, H)
            path.close()
            canvas.drawPath(path, paint)

            if (season == "winter") {
                paint.color = 0xE8F1F5F9.toInt()
                canvas.drawRoundRect(RectF(x - 2f, topY - 4f, x + fw + depth * 0.9f, topY + 6f), 4f, 4f, paint)
            }

            if (dark) {
                for (i in 0..2) {
                    val wx = x + fw * (0.20f + i * 0.27f)
                    val wy = topY + bh * 0.34f
                    paint.color = if (modern) 0x9938BDF8.toInt() else (if (i % 2 == 0) 0x99FFE082.toInt() else 0x807DD3FC.toInt())
                    canvas.drawRoundRect(RectF(wx, wy, wx + fw * 0.16f, wy + H * 0.036f), 3f, 3f, paint)
                }
            }
            x += fw + depth * 0.65f + W * (0.018f + rng.nextFloat() * 0.025f)
        }

        val groundTop = H * 0.84f
        paint.shader = LinearGradient(
            0f, groundTop, 0f, H,
            intArrayOf(frontColor, 0xFF040712.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, groundTop, W, H, paint)
        paint.shader = null
    }

    // ===================== CROPPED SUMMER BEACH (0.54..1.00 H) =====================

    private fun renderBeachFar(canvas: Canvas, W: Float, H: Float, skyKey: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val seaTop = H * 0.18f

        paint.color = if (dark) 0xFF142848.toInt() else 0xFF3E7FA3.toInt()
        val p = Path().apply {
            moveTo(0f, seaTop)
            cubicTo(W * 0.14f, seaTop - H * 0.16f, W * 0.28f, seaTop - H * 0.06f, W * 0.42f, seaTop)
            cubicTo(W * 0.64f, seaTop - H * 0.10f, W * 0.80f, seaTop - H * 0.18f, W, seaTop - H * 0.04f)
            lineTo(W, seaTop + 8f)
            lineTo(0f, seaTop + 8f)
            close()
        }
        canvas.drawPath(p, paint)

        paint.shader = LinearGradient(
            0f, seaTop, 0f, H * 0.78f,
            if (dark) intArrayOf(0xFF0B2545.toInt(), 0xFF0F4C75.toInt())
            else intArrayOf(0xFF0096C7.toInt(), 0xFF48CAE4.toInt(), 0xFF90E0EF.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, seaTop, W, H * 0.80f, paint)
        paint.shader = null
    }

    private fun renderBeachMid(canvas: Canvas, W: Float, H: Float, skyKey: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = isDarkSky(skyKey)
        val sandTop = H * 0.54f

        paint.color = if (dark) 0x60A5F3FC else 0xA8FFFFFF.toInt()
        val foam = Path().apply {
            moveTo(0f, sandTop + H * 0.02f)
            cubicTo(W * 0.25f, sandTop - H * 0.05f, W * 0.55f, sandTop + H * 0.06f, W, sandTop - H * 0.02f)
            lineTo(W, H)
            lineTo(0f, H)
            close()
        }
        canvas.drawPath(foam, paint)

        paint.shader = LinearGradient(
            0f, sandTop, 0f, H,
            if (dark) intArrayOf(0xFF6B533B.toInt(), 0xFF3E2D1E.toInt())
            else intArrayOf(0xFFFFE59E.toInt(), 0xFFF4C56D.toInt(), 0xFFD99A44.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        val dune = Path().apply {
            moveTo(0f, sandTop + H * 0.05f)
            cubicTo(W * 0.30f, sandTop - H * 0.02f, W * 0.70f, sandTop + H * 0.08f, W, sandTop + H * 0.015f)
            lineTo(W, H)
            lineTo(0f, H)
            close()
        }
        canvas.drawPath(dune, paint)
        paint.shader = null
    }

    private fun renderBeachNear(canvas: Canvas, W: Float, H: Float, skyKey: String) {
        val dark = isDarkSky(skyKey)
        val trunkCol = if (dark) 0xFF211813.toInt() else 0xFF6D4C34.toInt()
        val leafCol = if (dark) 0xFF0E2B22.toInt() else 0xFF1F7A4D.toInt()
        drawPalmTree(canvas, W * 0.06f, H * 0.85f, H * 0.72f, leanRight = true, trunkCol, leafCol)
        drawPalmTree(canvas, W * 0.94f, H * 0.88f, H * 0.62f, leanRight = false, trunkCol, leafCol)
    }

    private fun drawPalmTree(canvas: Canvas, baseX: Float, baseY: Float, height: Float, leanRight: Boolean, trunkCol: Int, leafCol: Int) {
        val dir = if (leanRight) 1f else -1f
        val topX = baseX + dir * height * 0.24f
        val topY = baseY - height
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trunkCol
            style = Paint.Style.STROKE
            strokeWidth = height * 0.065f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(Path().apply {
            moveTo(baseX, baseY)
            quadTo(baseX + dir * height * 0.06f, baseY - height * 0.55f, topX, topY)
        }, paint)

        paint.style = Paint.Style.FILL
        paint.color = leafCol
        val frond = Path()
        for (a in floatArrayOf(-155f, -120f, -65f, -20f, 15f, 165f)) {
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

    // ===================== OCEAN REEF (0.0..1.0 H) =====================

    private fun renderOceanFar(canvas: Canvas, W: Float, H: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, H * 0.62f,
            intArrayOf(0x4A99F6E4, 0x160EA5E9, 0x000369A1),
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
        paint.color = 0x700B3C5D
        canvas.drawPath(Path().apply {
            moveTo(0f, H * 0.72f)
            cubicTo(W * 0.22f, H * 0.58f, W * 0.48f, H * 0.78f, W * 0.72f, H * 0.63f)
            cubicTo(W * 0.86f, H * 0.56f, W * 0.94f, H * 0.68f, W, H * 0.64f)
            lineTo(W, H)
            lineTo(0f, H)
            close()
        }, paint)
    }

    private fun renderOceanMid(canvas: Canvas, W: Float, H: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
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
        canvas.drawPath(Path().apply {
            moveTo(0f, H * 0.86f)
            cubicTo(W * 0.30f, H * 0.81f, W * 0.68f, H * 0.90f, W, H * 0.84f)
            lineTo(W, H)
            lineTo(0f, H)
            close()
        }, paint)
        paint.shader = null
    }

    private fun renderGardenFar(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String) {
        val isNight = isDarkSky(skyKey)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isNight -> 0xFF0E2936.toInt()
                skyKey == "sunset" -> 0xFF4C3A57.toInt()
                season == "winter" -> 0xFF7B9EB2.toInt()
                else -> 0xFF3FA074.toInt()
            }
        }
        val path = Path().apply {
            moveTo(0f, H)
            lineTo(0f, H * 0.42f)
            cubicTo(W * 0.24f, H * 0.16f, W * 0.48f, H * 0.50f, W * 0.72f, H * 0.24f)
            quadTo(W * 0.88f, H * 0.14f, W, H * 0.36f)
            lineTo(W, H)
            close()
        }
        canvas.drawPath(path, p)
    }

    private fun renderGardenMid(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String) {
        val isNight = isDarkSky(skyKey)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isNight -> 0xFF0E3832.toInt()
                skyKey == "sunset" -> 0xFF355E4B.toInt()
                season == "winter" -> 0xFF9AC0AD.toInt()
                else -> 0xFF4CB963.toInt()
            }
        }
        canvas.drawPath(Path().apply {
            moveTo(0f, H)
            lineTo(0f, H * 0.54f)
            cubicTo(W * 0.28f, H * 0.36f, W * 0.62f, H * 0.60f, W, H * 0.42f)
            lineTo(W, H)
            close()
        }, p)
        // Picket fence
        p.color = if (isNight) 0x8894A3B8.toInt() else 0xCCF5F1E3.toInt()
        var fx = 0f
        while (fx < W) {
            canvas.drawRect(fx, H * 0.61f, fx + 9f, H * 0.70f, p)
            fx += 28f
        }
        // Blossom / lush trees
        val leaf1 = when {
            season == "spring" -> if (isNight) 0xFF915B7E.toInt() else 0xFFF7A8C4.toInt()
            isNight -> 0xFF1A5745.toInt()
            else -> 0xFF2B9348.toInt()
        }
        val leaf2 = when {
            season == "spring" -> if (isNight) 0xFFBD80A7.toInt() else 0xFFFFD1E3.toInt()
            isNight -> 0xFF2B7A5D.toInt()
            else -> 0xFF55A630.toInt()
        }
        for (xf in floatArrayOf(0.10f, 0.24f, 0.76f, 0.90f)) {
            val tx = W * xf
            val ty = H * 0.52f
            p.color = if (isNight) 0xFF3B2820.toInt() else 0xFF6F4E37.toInt()
            canvas.drawRect(tx - 10f, ty, tx + 10f, ty + H * 0.18f, p)
            p.color = leaf1
            canvas.drawCircle(tx, ty - 18f, 52f, p)
            canvas.drawCircle(tx - 36f, ty + 8f, 36f, p)
            canvas.drawCircle(tx + 36f, ty + 8f, 36f, p)
            p.color = leaf2
            canvas.drawCircle(tx - 14f, ty - 32f, 26f, p)
        }
        // Wooden park bench
        val bx = W * 0.66f
        val by = H * 0.67f
        p.color = if (isNight) 0xFF432A1F.toInt() else 0xFF8B5A2B.toInt()
        canvas.drawRoundRect(RectF(bx - 52f, by, bx + 52f, by + 10f), 4f, 4f, p)
        canvas.drawRoundRect(RectF(bx - 52f, by - 22f, bx + 52f, by - 12f), 4f, 4f, p)
        canvas.drawRect(bx - 42f, by - 24f, bx - 34f, by + 32f, p)
        canvas.drawRect(bx + 34f, by - 24f, bx + 42f, by + 32f, p)
    }

    private fun renderGardenNear(canvas: Canvas, W: Float, H: Float, skyKey: String, season: String) {
        val isNight = isDarkSky(skyKey)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, H * 0.66f, 0f, H,
            if (isNight) 0xFF12463A.toInt() else 0xFF5DC46A.toInt(),
            if (isNight) 0xFF0A2822.toInt() else 0xFF2E7D43.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(Path().apply {
            moveTo(0f, H)
            lineTo(0f, H * 0.70f)
            quadTo(W * 0.5f, H * 0.63f, W, H * 0.70f)
            lineTo(W, H)
            close()
        }, p)
        p.shader = null
        // Stepping path
        p.color = if (isNight) 0xFF4B5563.toInt() else 0xFFD6C7A9.toInt()
        canvas.drawPath(Path().apply {
            moveTo(W * 0.10f, H * 0.90f)
            quadTo(W * 0.5f, H * 0.80f, W * 0.90f, H * 0.90f)
            lineTo(W * 0.96f, H * 0.98f)
            quadTo(W * 0.5f, H * 0.92f, W * 0.04f, H * 0.98f)
            close()
        }, p)
        // Wildflowers
        val fCols = if (season == "spring") {
            intArrayOf(0xFFFF99C8.toInt(), 0xFFFFD166.toInt(), 0xFFA0C4FF.toInt(), 0xFFFFFFFF.toInt())
        } else {
            intArrayOf(0xFFFF9800.toInt(), 0xFFFFD54F.toInt(), 0xFFEC407A.toInt(), 0xFFFCE4EC.toInt())
        }
        val rng = Random(77)
        for (i in 0 until 24) {
            val flx = W * (0.04f + (i / 24f) * 0.92f + rng.nextFloat() * 0.02f)
            val fly = H * (0.76f + if (i % 3 == 0) 0.16f else 0.02f + rng.nextFloat() * 0.04f)
            p.color = fCols[i % fCols.size]
            canvas.drawCircle(flx, fly, 6.5f, p)
            p.color = 0xFFFFF8E1.toInt()
            canvas.drawCircle(flx, fly, 2.5f, p)
        }
        // Garden lantern
        val lx = W * 0.17f
        val ly = H * 0.72f
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isNight) 0xFF334155.toInt() else 0xFF5D4037.toInt()
            strokeWidth = 6f
        }
        canvas.drawLine(lx, ly + 20f, lx, ly - 58f, lp)
        if (isNight || skyKey == "sunset") {
            p.color = 0x44FFD43B
            canvas.drawCircle(lx, ly - 64f, 34f, p)
        }
        p.color = if (isNight || skyKey == "sunset") 0xFFFFE082.toInt() else 0xFFFFF3C4.toInt()
        canvas.drawRoundRect(RectF(lx - 9f, ly - 74f, lx + 9f, ly - 54f), 5f, 5f, p)
    }

    fun release() {
        farBitmap?.recycle()
        midBitmap?.recycle()
        nearBitmap?.recycle()
        farBitmap = null
        midBitmap = null
        nearBitmap = null
        cachedKey = ""
    }
}
