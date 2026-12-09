package com.orbi.pet

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.switchmaterial.SwitchMaterial
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var previewWebView: WebView
    private lateinit var config: JSONObject

    private val petOptions = listOf(
        "orbi" to "🟡 Orbi",
        "dog" to "🐶 Doggy",
        "cat" to "🐱 Kitty",
        "bird" to "🐥 Bird",
        "bunny" to "🐰 Bunny",
        "panda" to "🐼 Panda",
        "fox" to "🦊 Fox",
        "bear" to "🐻 Bear",
        "frog" to "🐸 Frog",
        "penguin" to "🐧 Penguin",
        "owl" to "🦉 Owl",
        "alien" to "👾 Alien"
    )

    private val genderOptions = listOf(
        "neutral" to "✨ Classic",
        "male" to "🕶️ Gents",
        "female" to "🎀 Lady"
    )

    private val vibeOptions = listOf(
        "cute" to "🥰 Cute",
        "funny" to "😜 Funny",
        "mature" to "🎩 Mature"
    )

    private val skinOptions = listOf(
        "natural" to "🎨 Natural",
        "gold" to "☀️ Gold",
        "peach" to "🍑 Peach",
        "mint" to "🌿 Mint",
        "cyan" to "💎 Cyan",
        "lavender" to "🔮 Lavender",
        "rose" to "🌸 Rose",
        "midnight" to "🌙 Amber"
    )

    private val accessoryOptions = listOf(
        "auto" to "🕒 Auto (Smart)",
        "ribbon" to "🎀 Ribbon",
        "flower" to "🌸 Flower",
        "sunglasses" to "🕶️ Shades",
        "cap" to "🧢 Cap",
        "headphones" to "🎧 Beats",
        "crown" to "👑 Crown",
        "chai" to "☕ Chai",
        "nightcap" to "😴 Cap",
        "none" to "🚫 None"
    )

    private val musicOptions = listOf(
        "off" to "🔇 Off",
        "lofi" to "🎹 Lo-Fi",
        "rain" to "🌧️ Rain",
        "crickets" to "🦗 Night",
        "musicbox" to "🎵 Chimes"
    )

    private val skyOptions = listOf(
        "auto" to "🕒 Auto Clock",
        "sunrise" to "🌅 Sunrise",
        "day" to "☀️ Day",
        "sunset" to "🌇 Sunset",
        "night" to "🌙 Night",
        "aurora" to "🌌 Aurora",
        "pastel" to "🎀 Pastel"
    )

    private val energyOptions = listOf(
        "chill" to "😌 Chill",
        "normal" to "✨ Normal",
        "hyper" to "⚡ Hyper"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        config = OrbiConfig.getSettingsObj(this)
        setupPreviewWebView()
        setupControls()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupPreviewWebView() {
        previewWebView = findViewById(R.id.previewWebView)
        previewWebView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        previewWebView.addJavascriptInterface(object {
            @JavascriptInterface
            fun getSettingsJson(): String = OrbiConfig.getSettingsJson(this@MainActivity)
        }, "OrbiBridge")

        previewWebView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                pushConfigToPreview()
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
        previewWebView.loadUrl(OrbiConfig.getTargetUrl(this))
    }

    private fun setupControls() {
        findViewById<Button>(R.id.btnSetWallpaper).setOnClickListener {
            openLiveWallpaperPicker()
        }

        findViewById<TextView>(R.id.btnPreviewCycle).setOnClickListener {
            previewWebView.evaluateJavascript("window.orbiToggleDemo && window.orbiToggleDemo();", null)
        }

        populateChips(findViewById(R.id.chipGroupPet), petOptions, config.optString("petType", "orbi")) {
            updateConfig("petType", it)
        }
        populateChips(findViewById(R.id.chipGroupGender), genderOptions, config.optString("gender", "neutral")) {
            updateConfig("gender", it)
        }
        populateChips(findViewById(R.id.chipGroupVibe), vibeOptions, config.optString("vibe", "cute")) {
            updateConfig("vibe", it)
        }
        populateChips(findViewById(R.id.chipGroupSkin), skinOptions, config.optString("skin", "natural")) {
            updateConfig("skin", it)
        }
        populateChips(findViewById(R.id.chipGroupAccessory), accessoryOptions, config.optString("accessory", "auto")) {
            updateConfig("accessory", it)
        }
        populateChips(findViewById(R.id.chipGroupMusic), musicOptions, config.optString("musicMode", "off")) {
            updateConfig("musicMode", it)
        }
        populateChips(findViewById(R.id.chipGroupSky), skyOptions, config.optString("skyMode", "auto")) {
            updateConfig("skyMode", it)
        }
        populateChips(findViewById(R.id.chipGroupEnergy), energyOptions, config.optString("energy", "normal")) {
            updateConfig("energy", it)
        }

        // Size Slider (0.70 .. 1.30)
        val tvSize = findViewById<TextView>(R.id.tvSizeLabel)
        val seekSize = findViewById<SeekBar>(R.id.seekSize)
        val curSize = config.optDouble("sizeScale", 1.0)
        seekSize.progress = ((curSize - 0.70) * 100).toInt().coerceIn(0, 60)
        tvSize.text = "Pet Size: ${(curSize * 100).toInt()}%"
        seekSize.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val scale = 0.70 + (p / 100.0)
            tvSize.text = "Pet Size: ${(scale * 100).toInt()}%"
            updateConfig("sizeScale", scale)
        })

        // Position Y Slider (0.32 .. 0.72)
        val seekPosY = findViewById<SeekBar>(R.id.seekPosY)
        val curPos = config.optDouble("posY", 0.54)
        seekPosY.progress = ((curPos - 0.32) * 100).toInt().coerceIn(0, 40)
        seekPosY.setOnSeekBarChangeListener(simpleSeekListener { p ->
            updateConfig("posY", 0.32 + (p / 100.0))
        })

        // Sound FX Switch & Volume
        val switchSfx = findViewById<SwitchMaterial>(R.id.switchSfx)
        switchSfx.isChecked = config.optBoolean("sfxEnabled", true)
        switchSfx.setOnCheckedChangeListener { _, checked -> updateConfig("sfxEnabled", checked) }

        val seekSfxVol = findViewById<SeekBar>(R.id.seekSfxVol)
        seekSfxVol.progress = (config.optDouble("sfxVolume", 0.75) * 100).toInt().coerceIn(0, 100)
        seekSfxVol.setOnSeekBarChangeListener(simpleSeekListener { p -> updateConfig("sfxVolume", p / 100.0) })

        // Music Volume
        val seekMusicVol = findViewById<SeekBar>(R.id.seekMusicVol)
        seekMusicVol.progress = (config.optDouble("musicVolume", 0.45) * 100).toInt().coerceIn(0, 100)
        seekMusicVol.setOnSeekBarChangeListener(simpleSeekListener { p -> updateConfig("musicVolume", p / 100.0) })

        // Skyline Switch
        val switchSkyline = findViewById<SwitchMaterial>(R.id.switchSkyline)
        switchSkyline.isChecked = config.optBoolean("showSkyline", true)
        switchSkyline.setOnCheckedChangeListener { _, checked -> updateConfig("showSkyline", checked) }

        // Sleep & Wake Hours
        val tvSleep = findViewById<TextView>(R.id.tvSleepLabel)
        val seekSleep = findViewById<SeekBar>(R.id.seekSleepHour)
        val sleepH = config.optInt("sleepHour", 23)
        seekSleep.progress = sleepH
        tvSleep.text = "Sleep Time: ${formatHour(sleepH)}"
        seekSleep.setOnSeekBarChangeListener(simpleSeekListener { p ->
            tvSleep.text = "Sleep Time: ${formatHour(p)}"
            updateConfig("sleepHour", p)
        })

        val tvWake = findViewById<TextView>(R.id.tvWakeLabel)
        val seekWake = findViewById<SeekBar>(R.id.seekWakeHour)
        val wakeH = config.optInt("wakeHour", 6)
        seekWake.progress = wakeH
        tvWake.text = "Wake Time: ${formatHour(wakeH)}"
        seekWake.setOnSeekBarChangeListener(simpleSeekListener { p ->
            tvWake.text = "Wake Time: ${formatHour(p)}"
            updateConfig("wakeHour", p)
        })

        // Live Cloud Sync URL
        val etLiveUrl = findViewById<EditText>(R.id.etLiveUrl)
        etLiveUrl.setText(OrbiConfig.getLiveUrl(this))
        findViewById<Button>(R.id.btnSaveUrl).setOnClickListener {
            val url = etLiveUrl.text.toString().trim()
            OrbiConfig.setLiveUrl(this, url)
            previewWebView.clearCache(true)
            previewWebView.loadUrl(OrbiConfig.getTargetUrl(this))
            Toast.makeText(
                this,
                if (url.isBlank()) "Switched to built-in offline Orbi!" else "Live Sync URL saved & refreshed!",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun populateChips(
        group: ChipGroup,
        items: List<Pair<String, String>>,
        selectedKey: String,
        onSelect: (String) -> Unit
    ) {
        group.removeAllViews()
        items.forEach { (key, label) ->
            val chip = Chip(this).apply {
                text = label
                isCheckable = true
                isChecked = (key == selectedKey)
                setOnClickListener { onSelect(key) }
            }
            group.addView(chip)
        }
    }

    private fun updateConfig(key: String, value: Any) {
        config.put(key, value)
        OrbiConfig.saveSettingsObj(this, config)
        pushConfigToPreview()
    }

    private fun pushConfigToPreview() {
        val quoted = JSONObject.quote(config.toString())
        previewWebView.evaluateJavascript("window.applyOrbiConfig && window.applyOrbiConfig($quoted);", null)
    }

    private fun openLiveWallpaperPicker() {
        try {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(this@MainActivity, OrbiWallpaperService::class.java)
                )
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                Toast.makeText(this, "Long-press Home Screen → Wallpapers → Live Wallpapers → ORBI", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun formatHour(h: Int): String {
        val ampm = if (h >= 12) "PM" else "AM"
        val hh = if (h % 12 == 0) 12 else h % 12
        return "$hh:00 $ampm"
    }

    private fun simpleSeekListener(onProgress: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onProgress(progress)
        }
        override fun onStartTrackingTouch(sb: SeekBar?) {}
        override fun onStopTrackingTouch(sb: SeekBar?) {}
    }

    override fun onResume() {
        super.onResume()
        previewWebView.onResume()
        previewWebView.evaluateJavascript("window.orbiSetVisible && window.orbiSetVisible(true);", null)
    }

    override fun onPause() {
        previewWebView.evaluateJavascript("window.orbiSetVisible && window.orbiSetVisible(false);", null)
        previewWebView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        previewWebView.destroy()
        super.onDestroy()
    }
}
