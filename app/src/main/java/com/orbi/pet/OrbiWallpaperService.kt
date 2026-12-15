package com.orbi.pet

import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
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
        private var isEngineVisible = false
        private var hasValidSurface = false

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            renderer.applyConfigJson(OrbiConfig.getSettingsJson(this@OrbiWallpaperService))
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
                drawSingleFrame(System.nanoTime())
                startVSyncLoop()
            } else {
                stopVSyncLoop()
            }
        }

        private fun startVSyncLoop() {
            Choreographer.getInstance().removeFrameCallback(this)
            Choreographer.getInstance().postFrameCallback(this)
        }

        private fun stopVSyncLoop() {
            Choreographer.getInstance().removeFrameCallback(this)
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!isEngineVisible || !hasValidSurface) return
            drawSingleFrame(frameTimeNanos)
            Choreographer.getInstance().postFrameCallback(this)
        }

        private fun drawSingleFrame(frameTimeNanos: Long) {
            val holder = surfaceHolder ?: return
            if (!holder.surface.isValid) return

            val canvas = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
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
                MotionEvent.ACTION_DOWN -> renderer.onPointerDown(event.x, event.y)
                MotionEvent.ACTION_MOVE -> renderer.onPointerMove(event.x, event.y)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> renderer.onPointerUp()
            }
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            if (key == OrbiConfig.KEY_CONFIG_JSON) {
                mainHandler.post {
                    renderer.applyConfigJson(OrbiConfig.getSettingsJson(this@OrbiWallpaperService))
                    if (isEngineVisible) {
                        drawSingleFrame(System.nanoTime())
                    }
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            hasValidSurface = false
            stopVSyncLoop()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            isEngineVisible = false
            hasValidSurface = false
            stopVSyncLoop()
            OrbiConfig.prefs(this@OrbiWallpaperService).unregisterOnSharedPreferenceChangeListener(this)
            audioEngine.release()
            super.onDestroy()
        }
    }
}
