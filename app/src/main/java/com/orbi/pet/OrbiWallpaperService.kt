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
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.Display
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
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
        private var lastSurfaceWidth = 0
        private var lastSurfaceHeight = 0
        private var isPageLoaded = false
        private var lastRecoveryElapsed = 0L
        private var lastVisibleElapsed = 0L

        // Unthrottled Choreographer callback matching native display VSync (60Hz / 90Hz / 120Hz / 144Hz / 165Hz)
        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!usingSoftwareFallback || !isEngineVisible) return
                drawSoftwareFrame()
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

        private val watchdogRunnable = Runnable {
            if (!isEngineVisible) return@Runnable
            val wv = webView
            val holder = surfaceHolder
            if (wv == null || holder == null || !holder.surface.isValid) {
                triggerSafeRecovery(holder)
                return@Runnable
            }
            if (!usingSoftwareFallback) {
                val presInvalid = (presentation == null ||
                    presentation?.isShowing != true ||
                    virtualDisplay?.display?.isValid != true)
                if (presInvalid) {
                    triggerSafeRecovery(holder)
                    return@Runnable
                }
            }
            if (!isPageLoaded) return@Runnable

            wv.evaluateJavascript(
                "(function(){ if(!window.__orbiHeartbeat) return 'ok'; return (performance.now() - window.__orbiHeartbeat) > 2500 ? 'frozen' : 'ok'; })()"
            ) { res ->
                if (!isEngineVisible) return@evaluateJavascript
                if (res != null && res.contains("frozen")) {
                    triggerSafeRecovery(holder)
                }
            }
        }

        private fun triggerSafeRecovery(holder: SurfaceHolder?) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastRecoveryElapsed < 10_000L) return
            lastRecoveryElapsed = now
            if (holder != null && holder.surface.isValid && lastSurfaceWidth > 0 && lastSurfaceHeight > 0) {
                setupRenderer(holder, lastSurfaceWidth, lastSurfaceHeight)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            OrbiConfig.prefs(this@OrbiWallpaperService).registerOnSharedPreferenceChangeListener(this)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            lastSurfaceWidth = width
            lastSurfaceHeight = height
            mainHandler.post { setupRenderer(holder, width, height) }
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            mainHandler.post {
                val presBroken = !usingSoftwareFallback &&
                    (presentation == null || presentation?.isShowing != true || virtualDisplay?.display?.isValid != true)
                if (webView == null || presBroken) {
                    if (holder.surface.isValid && lastSurfaceWidth > 0 && lastSurfaceHeight > 0) {
                        setupRenderer(holder, lastSurfaceWidth, lastSurfaceHeight)
                    }
                } else {
                    webView?.invalidate()
                }
            }
        }

        @SuppressLint("SetJavaScriptEnabled")
        private fun setupRenderer(holder: SurfaceHolder, width: Int, height: Int) {
            teardownRenderer()
            if (width <= 0 || height <= 0 || !holder.surface.isValid) return

            isPageLoaded = false
            val wv = createOrbiWebView()
            webView = wv

            try {
                wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
                val dpi = resources.displayMetrics.densityDpi
                val vd = dm.createVirtualDisplay(
                    "OrbiLiveWallpaper",
                    width,
                    height,
                    dpi,
                    holder.surface,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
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
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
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
                        isPageLoaded = true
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

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        mainHandler.post {
                            triggerSafeRecovery(surfaceHolder)
                        }
                        return true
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
            mainHandler.removeCallbacks(watchdogRunnable)
            mainHandler.post {
                if (visible) {
                    val now = SystemClock.elapsedRealtime()
                    val idleDuration = if (lastVisibleElapsed > 0L) (now - lastVisibleElapsed) else 0L
                    lastVisibleElapsed = now

                    val holder = surfaceHolder
                    val presBroken = !usingSoftwareFallback &&
                        (presentation == null || presentation?.isShowing != true || virtualDisplay?.display?.isValid != true)

                    if (webView == null || presBroken || idleDuration > 6 * 60 * 60 * 1000L) {
                        if (holder != null && holder.surface.isValid && lastSurfaceWidth > 0 && lastSurfaceHeight > 0) {
                            setupRenderer(holder, lastSurfaceWidth, lastSurfaceHeight)
                        }
                    } else {
                        webView?.onResume()
                        pushConfig()
                        setWebVisible(true)
                        webView?.invalidate()
                        if (usingSoftwareFallback) {
                            Choreographer.getInstance().postFrameCallback(frameCallback)
                        }
                        mainHandler.postDelayed(watchdogRunnable, 2200L)
                    }
                } else {
                    lastVisibleElapsed = SystemClock.elapsedRealtime()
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
                if (key == OrbiConfig.KEY_CONFIG_JSON) {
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
            mainHandler.removeCallbacks(watchdogRunnable)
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
            isPageLoaded = false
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
