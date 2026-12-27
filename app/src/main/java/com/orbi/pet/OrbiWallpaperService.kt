package com.orbi.pet

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat

/**
 * Ultra-lightweight, battery & thermal optimized Live Wallpaper engine (Android 8.0 → 17+).
 * - Zero idle 120Hz Choreographer polling: uses smart Handler delays when throttled.
 * - Zero CPU/GPU/audio usage when hidden or screen is off.
 * - Reacts to Power Save Mode, Battery Low, Thermal Status (API 29+), and onTrimMemory().
 */
class OrbiWallpaperService : WallpaperService() {

    private var activeEngine: OrbiEngine? = null

    override fun onCreateEngine(): Engine = OrbiEngine().also { activeEngine = it }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            activeEngine?.releaseCachesUnderMemoryPressure()
        }
    }

    inner class OrbiEngine : Engine(),
        SharedPreferences.OnSharedPreferenceChangeListener,
        Choreographer.FrameCallback {

        private val mainHandler = Handler(Looper.getMainLooper())
        private val audioEngine = OrbiAudioEngine()
        private val renderer = OrbiRenderer(audioEngine)

        @Volatile private var isEngineVisible = false
        @Volatile private var hasValidSurface = false
        @Volatile private var lastDrawElapsedMs = 0L
        @Volatile private var usingChoreographer = false

        private val throttledFrameRunnable = Runnable {
            if (!isEngineVisible || !hasValidSurface) return@Runnable
            drawSingleFrame(System.nanoTime())
            scheduleNextFrame()
        }

        private val watchdogRunnable = object : Runnable {
            override fun run() {
                if (!isEngineVisible) return
                OrbiPerformanceProfile.refreshFromSystem(this@OrbiWallpaperService, force = false)
                val stalledMs = SystemClock.elapsedRealtime() - lastDrawElapsedMs
                if (hasValidSurface && stalledMs > 2000L) {
                    drawSingleFrame(System.nanoTime())
                    scheduleNextFrame()
                }
                mainHandler.postDelayed(this, 3000L)
            }
        }

        private val systemStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        val pm = context?.getSystemService(Context.POWER_SERVICE) as? PowerManager
                        OrbiPerformanceProfile.updatePowerSaveFlag(pm?.isPowerSaveMode == true)
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
                        if (level >= 0) {
                            OrbiPerformanceProfile.updateBatteryState((level * 100) / scale, charging)
                        }
                    }
                    Intent.ACTION_SCREEN_OFF -> {
                        stopFrameLoop()
                        stopWatchdog()
                        audioEngine.stopAmbient()
                    }
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            OrbiPerformanceProfile.refreshFromSystem(this@OrbiWallpaperService, force = true)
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

            try {
                val filter = IntentFilter().apply {
                    addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(Intent.ACTION_SCREEN_OFF)
                }
                ContextCompat.registerReceiver(
                    this@OrbiWallpaperService,
                    systemStateReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
            } catch (_: Exception) {
            }
        }

        fun releaseCachesUnderMemoryPressure() {
            if (!isEngineVisible) {
                renderer.releaseWorldCaches()
            }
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
                scheduleNextFrame()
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
                OrbiPerformanceProfile.refreshFromSystem(this@OrbiWallpaperService, force = false)
                lastDrawElapsedMs = SystemClock.elapsedRealtime()
                drawSingleFrame(System.nanoTime())
                scheduleNextFrame()
                startWatchdog()
                OrbiWeatherEngine.maybeRefresh(this@OrbiWallpaperService, force = false) { fresh ->
                    if (fresh != null) renderer.applyWeatherState(fresh)
                }
            } else {
                stopFrameLoop()
                stopWatchdog()
            }
        }

        private fun scheduleNextFrame() {
            stopFrameLoop()
            if (!isEngineVisible || !hasValidSurface) return
            val targetIntervalMs = renderer.getTargetFrameIntervalMs()
            if (targetIntervalMs <= 16L) {
                usingChoreographer = true
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                usingChoreographer = false
                mainHandler.postDelayed(throttledFrameRunnable, targetIntervalMs)
            }
        }

        private fun stopFrameLoop() {
            if (usingChoreographer) {
                Choreographer.getInstance().removeFrameCallback(this)
                usingChoreographer = false
            }
            mainHandler.removeCallbacks(throttledFrameRunnable)
        }

        private fun startWatchdog() {
            mainHandler.removeCallbacks(watchdogRunnable)
            mainHandler.postDelayed(watchdogRunnable, 3000L)
        }

        private fun stopWatchdog() {
            mainHandler.removeCallbacks(watchdogRunnable)
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!isEngineVisible || !hasValidSurface) {
                usingChoreographer = false
                return
            }
            val targetIntervalMs = renderer.getTargetFrameIntervalMs()
            val nowMs = SystemClock.elapsedRealtime()
            if (targetIntervalMs == 0L || (nowMs - lastDrawElapsedMs) >= targetIntervalMs) {
                drawSingleFrame(frameTimeNanos)
            }
            scheduleNextFrame()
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
                    lastDrawElapsedMs = 0L
                    if (isEngineVisible && hasValidSurface) scheduleNextFrame()
                }
                MotionEvent.ACTION_MOVE -> {
                    renderer.onPointerMove(event.x, event.y)
                    if (isEngineVisible && hasValidSurface && !usingChoreographer) scheduleNextFrame()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> renderer.onPointerUp()
            }
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            when (key) {
                OrbiConfig.KEY_CONFIG_JSON -> mainHandler.post {
                    renderer.applyConfigJson(OrbiConfig.getSettingsJson(this@OrbiWallpaperService))
                    if (isEngineVisible) {
                        drawSingleFrame(System.nanoTime())
                        scheduleNextFrame()
                    }
                }
                OrbiConfig.KEY_WEATHER_CACHE_JSON -> mainHandler.post {
                    renderer.applyWeatherState(OrbiWeatherEngine.loadCachedState(this@OrbiWallpaperService))
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            hasValidSurface = false
            stopFrameLoop()
            stopWatchdog()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            isEngineVisible = false
            hasValidSurface = false
            stopFrameLoop()
            stopWatchdog()
            mainHandler.removeCallbacksAndMessages(null)
            try {
                unregisterReceiver(systemStateReceiver)
            } catch (_: Exception) {
            }
            OrbiConfig.prefs(this@OrbiWallpaperService).unregisterOnSharedPreferenceChangeListener(this)
            if (activeEngine === this) activeEngine = null
            audioEngine.release()
            renderer.release()
            super.onDestroy()
        }
    }
}
