package com.orbi.pet

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.content.SharedPreferences
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.Display
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONObject

class OrbiWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = OrbiEngine()

    inner class OrbiEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {

        private val mainHandler = Handler(Looper.getMainLooper())
        private var webView: WebView? = null
        private var virtualDisplay: VirtualDisplay? = null
        private var presentation: OrbiPresentation? = null
        private var usingSoftwareFallback = false
        private var isEngineVisible = false

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!usingSoftwareFallback || !isEngineVisible) return
                drawSoftwareFrame()
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            OrbiConfig.prefs(this@OrbiWallpaperService).registerOnSharedPreferenceChangeListener(this)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            mainHandler.post { setupRenderer(holder, width, height) }
        }

        @SuppressLint("SetJavaScriptEnabled")
        private fun setupRenderer(holder: SurfaceHolder, width: Int, height: Int) {
            teardownRenderer()
            if (width <= 0 || height <= 0) return

            val wv = createOrbiWebView()
            webView = wv

            try {
                val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
                val dpi = resources.displayMetrics.densityDpi
                val vd = dm.createVirtualDisplay(
                    "OrbiLiveWallpaper",
                    width,
                    height,
                    dpi,
                    holder.surface,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                ) ?: throw IllegalStateException("VirtualDisplay unavailable")
                val disp = vd.display ?: throw IllegalStateException("Display unavailable")
                val pres = OrbiPresentation(this@OrbiWallpaperService, disp, wv)
                pres.show()
                virtualDisplay = vd
                presentation = pres
                usingSoftwareFallback = false
            } catch (_: Exception) {
                usingSoftwareFallback = true
                wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                val wSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
                val hSpec = View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
                wv.measure(wSpec, hSpec)
                wv.layout(0, 0, width, height)
                if (isEngineVisible) {
                    Choreographer.getInstance().postFrameCallback(frameCallback)
                }
            }

            wv.loadUrl(OrbiConfig.getTargetUrl(this@OrbiWallpaperService))
        }

        @SuppressLint("SetJavaScriptEnabled")
        private fun createOrbiWebView(): WebView {
            return WebView(this@OrbiWallpaperService).apply {
                setBackgroundColor(0xFF070B19.toInt())
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                }
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun getSettingsJson(): String = OrbiConfig.getSettingsJson(this@OrbiWallpaperService)
                }, "OrbiBridge")

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        pushConfig()
                        setWebVisible(isEngineVisible)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true && view?.url != OrbiConfig.OFFLINE_ASSET_URL) {
                            view?.loadUrl(OrbiConfig.OFFLINE_ASSET_URL)
                        }
                    }
                }
            }
        }

        private fun drawSoftwareFrame() {
            val wv = webView ?: return
            val holder = surfaceHolder ?: return
            val canvas = try { holder.lockCanvas() } catch (_: Exception) { null }
            if (canvas != null) {
                try {
                    wv.draw(canvas)
                } finally {
                    try { holder.unlockCanvasAndPost(canvas) } catch (_: Exception) {}
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isEngineVisible = visible
            mainHandler.post {
                if (visible) {
                    webView?.onResume()
                    pushConfig()
                    setWebVisible(true)
                    if (usingSoftwareFallback) {
                        Choreographer.getInstance().postFrameCallback(frameCallback)
                    }
                } else {
                    setWebVisible(false)
                    webView?.onPause()
                    if (usingSoftwareFallback) {
                        Choreographer.getInstance().removeFrameCallback(frameCallback)
                    }
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            val copy = MotionEvent.obtain(event)
            mainHandler.post {
                try {
                    webView?.dispatchTouchEvent(copy)
                } finally {
                    copy.recycle()
                }
            }
        }

        override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
            mainHandler.post {
                if (key == OrbiConfig.KEY_LIVE_URL || key == OrbiConfig.KEY_CACHE_BUST) {
                    webView?.clearCache(true)
                    webView?.loadUrl(OrbiConfig.getTargetUrl(this@OrbiWallpaperService))
                } else if (key == OrbiConfig.KEY_CONFIG_JSON) {
                    pushConfig()
                }
            }
        }

        private fun pushConfig() {
            val quoted = JSONObject.quote(OrbiConfig.getSettingsJson(this@OrbiWallpaperService))
            webView?.evaluateJavascript("window.applyOrbiConfig && window.applyOrbiConfig($quoted);", null)
        }

        private fun setWebVisible(visible: Boolean) {
            webView?.evaluateJavascript("window.orbiSetVisible && window.orbiSetVisible($visible);", null)
        }

        private fun teardownRenderer() {
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            try { presentation?.dismiss() } catch (_: Exception) {}
            presentation = null
            try { virtualDisplay?.release() } catch (_: Exception) {}
            virtualDisplay = null
            try {
                webView?.stopLoading()
                webView?.destroy()
            } catch (_: Exception) {}
            webView = null
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            isEngineVisible = false
            mainHandler.post { teardownRenderer() }
        }

        override fun onDestroy() {
            OrbiConfig.prefs(this@OrbiWallpaperService).unregisterOnSharedPreferenceChangeListener(this)
            mainHandler.post { teardownRenderer() }
            super.onDestroy()
        }
    }

    private class OrbiPresentation(
        context: Context,
        display: Display,
        private val contentWebView: WebView
    ) : Presentation(context, display) {

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val root = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(
                contentWebView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            setContentView(root)
        }
    }
}
