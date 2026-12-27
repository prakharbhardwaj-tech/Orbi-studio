package com.orbi.pet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class OrbiPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val audioEngine = OrbiAudioEngine()
    private val renderer = OrbiRenderer(audioEngine)
    private var isActive = true

    var onMusicPillActivated: ((String) -> Unit)? = null
        set(value) {
            field = value
            renderer.onMusicPillActivated = value
        }

    var onTempleSoundAnswer: ((String, Boolean) -> Unit)? = null
        set(value) {
            field = value
            renderer.onTempleSoundAnswer = value
        }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        renderer.templeImageDir = context.filesDir
        renderer.applyConfigJson(OrbiConfig.getSettingsJson(context))
        renderer.applyWeatherState(OrbiWeatherEngine.loadCachedState(context))
    }

    fun applyConfigJson(json: String) {
        renderer.applyConfigJson(json)
        postInvalidateOnAnimation()
    }

    fun applyWeatherState(state: OrbiWeatherEngine.WeatherState) {
        renderer.applyWeatherState(state)
        postInvalidateOnAnimation()
    }

    fun setPreviewActive(active: Boolean) {
        isActive = active
        renderer.setVisible(active)
        if (active) {
            postInvalidateOnAnimation()
        }
    }

    fun triggerDemoTrick() {
        renderer.triggerDemoTrick()
        postInvalidateOnAnimation()
    }

    fun triggerQuickMood(action: String) {
        renderer.triggerQuickMood(action)
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        renderer.onSurfaceSizeChanged(w.toFloat(), h.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        renderer.renderFrame(canvas, System.nanoTime())
        if (isActive) {
            postInvalidateOnAnimation()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                renderer.onPointerDown(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> {
                renderer.onPointerMove(event.x, event.y)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                renderer.onPointerUp()
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        isActive = false
        audioEngine.release()
        renderer.release()
        super.onDetachedFromWindow()
    }
}
