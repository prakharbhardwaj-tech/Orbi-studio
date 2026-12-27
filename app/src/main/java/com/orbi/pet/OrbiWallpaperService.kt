package com.orbi.pet

import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder

class OrbiWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = OrbiEngine()

    inner class OrbiEngine : Engine(),
        SharedPreferences.OnSharedPreferenceChangeListener,
        Choreographer.FrameCallback {

        private val mainHandler = Handler(Looper.getMainLooper())
        private val audioEngine = OrbiAudioEngine()
        private val renderer = OrbiRenderer(audioEngine)

        @Volatile private var isEngineVisible = false
        @Volatile private var hasValidSurface = false
        @Volatile private var lastDrawElapsedMs = 0L

        private val watchdogRunnable = object : Runnable {
            override fun run() {
                if (!isEngineVisible) return
                val stalledMs = SystemClock.elapsedRealtime() - lastDrawElapsedMs
                if (hasValidSurface && stalledMs > 1200L) {
                    drawSingleFrame(System.nanoTime())
                    startVSyncLoop()
                }
                mainHandler.postDelayed(this, 1500L)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            renderer.onMusicPillActivated = { chosenMode ->
                OrbiConfig.updateSingleKey(this@OrbiWallpaperService, "musicMode", chosenMode)
            }
            renderer.templeImageDir = filesDir
            renderer.onTempleSoundAnswer = { key, yes ->
                val obj = OrbiConfig.getSettingsObj(this@OrbiWallpaperService)
                obj.put("templeAnswerKey", key)
                obj.put("templeAnswerYes", yes)
                OrbiConfig.saveSettingsObj(this@OrbiWallpaperService, obj)
            }
            renderer.applyConfigJson(OrbiConfig.getSettingsJson(this@OrbiWallpaperService))
            renderer.applyWeatherState(OrbiWeatherEngine.loadCachedState(this@OrbiWallpaperService))
            OrbiConfig.prefs(this@OrbiWallpaperService).registerOnSharedPreferenceChangeListener(this)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            hasValidSurface = true
            val frame = holder.surfaceFrame
            if (frame.width() > 0 && frame.height() > 0) {
                renderer.onSurfaceSizeChanged(frame.width().toFloat(), frame.height().toFloat())
            }
            drawSingleFrame(System.nanoTime())
            if (isEngineVisible) {
                startVSyncLoop()
                startWatchdog()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            hasValidSurface = true
            renderer.onSurfaceSizeChanged(width.toFloat(), height.toFloat())
            drawSingleFrame(System.nanoTime())
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            drawSingleFrame(System.nanoTime())
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isEngineVisible = visible
            renderer.setVisible(visible)
            if (visible) {
                lastDrawElapsedMs = SystemClock.elapsedRealtime()
                drawSingleFrame(System.nanoTime())
                startVSyncLoop()
                startWatchdog()
                // Quietly refresh cached weather only when >45 mins stale
                OrbiWeatherEngine.maybeRefresh(this@OrbiWallpaperService, force = false) { fresh ->
                    if (fresh != null) renderer.applyWeatherState(fresh)
                }
            } else {
                stopVSyncLoop()
                stopWatchdog()
            }
        }

        private fun startVSyncLoop() {
            Choreographer.getInstance().removeFrameCallback(this)
            Choreographer.getInstance().postFrameCallback(this)
        }

        private fun stopVSyncLoop() {
            Choreographer.getInstance().removeFrameCallback(this)
        }

        private fun startWatchdog() {
            mainHandler.removeCallbacks(watchdogRunnable)
            mainHandler.postDelayed(watchdogRunnable, 1500L)
        }

        private fun stopWatchdog() {
            mainHandler.removeCallbacks(watchdogRunnable)
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!isEngineVisible || !hasValidSurface) return
            val targetIntervalMs = renderer.getTargetFrameIntervalMs()
            val nowMs = SystemClock.elapsedRealtime()
            if (targetIntervalMs == 0L || (nowMs - lastDrawElapsedMs) >= targetIntervalMs) {
                drawSingleFrame(frameTimeNanos)
            }
            Choreographer.getInstance().postFrameCallback(this)
        }

        private fun drawSingleFrame(frameTimeNanos: Long) {
            val holder = surfaceHolder ?: return
            val surface = holder.surface ?: return
            if (!surface.isValid) return

            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (_: Exception) {
                try {
                    holder.lockCanvas()
                } catch (_: Exception) {
                    null
                }
            }

            if (canvas != null) {
                try {
                    renderer.renderFrame(canvas, frameTimeNanos)
                    lastDrawElapsedMs = SystemClock.elapsedRealtime()
                } catch (_: Exception) {
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Exception) {
                    }
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    renderer.onPointerDown(event.x, event.y)
                    lastDrawElapsedMs = 0L // render next frame immediately for crisp zero-latency touch!
                }
                MotionEvent.ACTION_MOVE -> renderer.onPointerMove(event.x, event.y)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> renderer.onPointerUp()
            }
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            when (key) {
                OrbiConfig.KEY_CONFIG_JSON -> mainHandler.post {
                    renderer.applyConfigJson(OrbiConfig.getSettingsJson(this@OrbiWallpaperService))
                    if (isEngineVisible) drawSingleFrame(System.nanoTime())
                }
                OrbiConfig.KEY_WEATHER_CACHE_JSON -> mainHandler.post {
                    renderer.applyWeatherState(OrbiWeatherEngine.loadCachedState(this@OrbiWallpaperService))
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            hasValidSurface = false
            stopVSyncLoop()
            stopWatchdog()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            isEngineVisible = false
            hasValidSurface = false
            stopVSyncLoop()
            stopWatchdog()
            OrbiConfig.prefs(this@OrbiWallpaperService).unregisterOnSharedPreferenceChangeListener(this)
            audioEngine.release()
            renderer.release()
            super.onDestroy()
        }
    }
}
