package com.orbi.pet

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var previewStage: OrbiPreviewView
    private lateinit var tvLiveStatus: TextView
    private lateinit var config: JSONObject

    private var pendingRelease: OrbiUpdater.ReleaseInfo? = null
    private var downloadStartedExternally = false

    private val uiStyleOptions = listOf(
        "hybrid" to "✨ Hybrid Mix",
        "classic" to "💛 Classic Gloss",
        "modern" to "🚀 Modern Crisp"
    )

    private val fxStyleOptions = listOf(
        "mix" to "🎆 Mix FX",
        "vector" to "💫 Vector",
        "classic" to "😍 Emoji Pops"
    )

    private val petOptions = listOf(
        "orbi" to "🟡 Orbi",
        "dog" to "🐶 Doggy",
        "cat" to "🐱 Kitty",
        "bird" to "🐦 Bird",
        "bunny" to "🐰 Bunny",
        "panda" to "🐼 Panda",
        "fox" to "🦊 Fox",
        "bear" to "🐻 Bear",
        "frog" to "🐸 Frog",
        "penguin" to "🐧 Penguin",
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
        "rain" to "🌧️ Rain",
        "lofi" to "🎹 Lo-Fi",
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applySystemInsets()

        config = OrbiConfig.getSettingsObj(this)
        previewStage = findViewById(R.id.previewStage)
        tvLiveStatus = findViewById(R.id.tvLiveStatus)
        previewStage.applyConfigJson(config.toString())
        refreshLiveStatusBadge()

        findViewById<View>(R.id.btnHelp).setOnClickListener {
            bounceTap(it)
            showHelpDialog()
        }

        setupControls()
        setupInAppUpdater()
    }

    private fun bounceTap(view: View) {
        view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(75L).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
        }.start()
    }

    private fun refreshLiveStatusBadge() {
        val petKey = config.optString("petType", "orbi")
        val skyKey = config.optString("skyMode", "auto")
        val petLabel = petOptions.firstOrNull { it.first == petKey }?.second ?: "🟡 Orbi"
        val skyShort = when (skyKey) {
            "sunrise" -> "🌅 Sunrise"
            "day" -> "☀️ Day"
            "sunset" -> "🌇 Sunset"
            "night" -> "🌙 Night"
            "aurora" -> "🌌 Aurora"
            "pastel" -> "🎀 Pastel"
            else -> "🕒 Auto"
        }
        tvLiveStatus.text = "$petLabel • $skyShort"
    }

    private fun applySystemInsets() {
        val topBar = findViewById<View>(R.id.topBar)
        val bottomDock = findViewById<View>(R.id.bottomDock)
        val baseTopPad = topBar.paddingTop
        val baseBottomPad = bottomDock.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootContainer)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.setPadding(
                topBar.paddingLeft,
                baseTopPad + bars.top,
                topBar.paddingRight,
                topBar.paddingBottom
            )
            bottomDock.setPadding(
                bottomDock.paddingLeft,
                bottomDock.paddingTop,
                bottomDock.paddingRight,
                baseBottomPad + bars.bottom
            )
            insets
        }
    }

    private fun showHelpDialog() {
        val helpMessage = """
            ✨ Hybrid UI Controls (v4.3.6):
            • Hybrid Mix: Classic jelly-gloss glow + Naye detailed pets + Mixed FX
            • Classic Gloss: Purana round shiny look + Warm cream moon
            • Modern Crisp: Sharp detailed animals + Pearly cratered moon
            • Quick Mood Dock: Preview ke neeche Happy, Love, Flip, aur Sleep seedha test karein!

            ─────────────────────

            🛠️ Troubleshooting (Agar Wallpaper Kabhi Ruke):

            1. Sabse Best Fix — Restart Phone:
               Ek baar Power Off / Restart karne se graphics memory refresh hoti hai aur ORBI smooth wapas chal padta hai.

            2. Dobara Wallpaper Set Karein:
               Neeche golden "Set ORBI as Live Wallpaper" button ek baar phir se dabayein.

            3. Battery Saver Se Chhoot (Ek Baar ki Setting):
               "App Battery Settings" kholkar Battery → Unrestricted / No Restrictions chunein.
        """.trimIndent()

        MaterialAlertDialogBuilder(this)
            .setTitle("❓ Help & Troubleshooting")
            .setMessage(helpMessage)
            .setNeutralButton("App Battery Settings") { _, _ ->
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (_: Exception) {
                    Toast.makeText(
                        this,
                        "Settings → Apps → ORBI → Battery → Unrestricted",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setPositiveButton("Got It", null)
            .show()
    }

    private fun setupInAppUpdater() {
        val tvVersion = findViewById<TextView>(R.id.tvVersionBadge)
        val btnCheckUpdate = findViewById<TextView>(R.id.btnCheckUpdate)
        val cardUpdate = findViewById<View>(R.id.cardUpdateBanner)
        val tvUpdateTitle = findViewById<TextView>(R.id.tvUpdateTitle)
        val tvUpdateVersionCompare = findViewById<TextView>(R.id.tvUpdateVersionCompare)
        val tvUpdateNotes = findViewById<TextView>(R.id.tvUpdateNotes)
        val tvUpdateStatus = findViewById<TextView>(R.id.tvUpdateStatus)
        val btnUpdateNow = findViewById<Button>(R.id.btnUpdateNow)
        val btnUpdateLater = findViewById<TextView>(R.id.btnUpdateLater)

        val currentVerName = OrbiUpdater.getCurrentVersionName(this)
        tvVersion.text = "v$currentVerName"

        if (OrbiUpdater.consumeJustUpdatedFlag(this)) {
            Toast.makeText(
                this,
                "🎉 Updated to ORBI v$currentVerName!",
                Toast.LENGTH_LONG
            ).show()
        }

        fun runCheck(manual: Boolean) {
            if (manual) {
                btnCheckUpdate.text = "Checking..."
            }
            OrbiUpdater.checkForUpdate(this) { available, info, isOffline ->
                val installedNow = OrbiUpdater.getCurrentVersionName(this)
                tvVersion.text = "v$installedNow"

                if (available && info != null) {
                    pendingRelease = info
                    btnCheckUpdate.text = "🔔 v${info.versionName}"
                    tvUpdateTitle.text = "🚀 New Update Available"
                    tvUpdateVersionCompare.text = "Installed: v$installedNow  →  New: v${info.versionName}"
                    tvUpdateNotes.text = info.notes
                    tvUpdateStatus.visibility = View.GONE
                    btnUpdateNow.isEnabled = true
                    btnUpdateNow.text = "Update Now"
                    cardUpdate.visibility = View.VISIBLE
                } else {
                    btnCheckUpdate.text = if (isOffline) "🔄 Update" else "✅ Up to date"
                    if (manual) {
                        val msg = if (isOffline) {
                            "Offline — ORBI wallpaper keeps running normally!"
                        } else {
                            "You're on the latest version (v$installedNow) ✅"
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        btnCheckUpdate.setOnClickListener {
            bounceTap(it)
            runCheck(manual = true)
        }

        btnUpdateLater.setOnClickListener {
            cardUpdate.visibility = View.GONE
            pendingRelease?.let {
                btnCheckUpdate.text = "🔔 v${it.versionName}"
            }
        }

        btnUpdateNow.setOnClickListener {
            val rel = pendingRelease ?: return@setOnClickListener
            val opened = OrbiUpdater.openExternalUpdateDownload(this, rel.apkUrl)
            if (opened) {
                downloadStartedExternally = true
                tvUpdateStatus.visibility = View.VISIBLE
                tvUpdateStatus.text = "⬇️ Downloading v${rel.versionName} in browser — tap notification once finished to install."
                btnUpdateNow.text = "Download Again"
            } else {
                tvUpdateStatus.visibility = View.VISIBLE
                tvUpdateStatus.text = "Unable to open browser. Please check internet connection."
            }
        }

        runCheck(manual = false)
    }

    private fun setupControls() {
        findViewById<View>(R.id.btnSetWallpaper).setOnClickListener {
            bounceTap(it)
            openLiveWallpaperPicker()
        }

        findViewById<View>(R.id.btnPreviewCycle).setOnClickListener {
            bounceTap(it)
            previewStage.triggerDemoTrick()
        }

        findViewById<View>(R.id.btnMoodHappy).setOnClickListener {
            bounceTap(it)
            previewStage.triggerQuickMood("happy")
        }
        findViewById<View>(R.id.btnMoodLove).setOnClickListener {
            bounceTap(it)
            previewStage.triggerQuickMood("love")
        }
        findViewById<View>(R.id.btnMoodFlip).setOnClickListener {
            bounceTap(it)
            previewStage.triggerQuickMood("flip")
        }
        findViewById<View>(R.id.btnMoodSleep).setOnClickListener {
            bounceTap(it)
            previewStage.triggerQuickMood("sleep")
        }

        populateChips(findViewById(R.id.chipGroupUiStyle), uiStyleOptions, config.optString("uiStyle", "hybrid")) {
            updateConfig("uiStyle", it)
        }
        populateChips(findViewById(R.id.chipGroupFxStyle), fxStyleOptions, config.optString("fxStyle", "mix")) {
            updateConfig("fxStyle", it)
            previewStage.triggerQuickMood("happy")
        }
        val switchAuraGlow = findViewById<SwitchMaterial>(R.id.switchAuraGlow)
        switchAuraGlow.isChecked = config.optBoolean("auraGlow", true)
        switchAuraGlow.setOnCheckedChangeListener { _, checked -> updateConfig("auraGlow", checked) }

        val switchTouchTrail = findViewById<SwitchMaterial>(R.id.switchTouchTrail)
        switchTouchTrail.isChecked = config.optBoolean("touchTrail", true)
        switchTouchTrail.setOnCheckedChangeListener { _, checked -> updateConfig("touchTrail", checked) }

        populateChips(findViewById(R.id.chipGroupPet), petOptions, config.optString("petType", "orbi")) {
            updateConfig("petType", it)
            refreshLiveStatusBadge()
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
            refreshLiveStatusBadge()
        }
        populateChips(findViewById(R.id.chipGroupEnergy), energyOptions, config.optString("energy", "normal")) {
            updateConfig("energy", it)
        }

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

        val seekPosY = findViewById<SeekBar>(R.id.seekPosY)
        val curPos = config.optDouble("posY", 0.54)
        seekPosY.progress = ((curPos - 0.32) * 100).toInt().coerceIn(0, 40)
        seekPosY.setOnSeekBarChangeListener(simpleSeekListener { p ->
            updateConfig("posY", 0.32 + (p / 100.0))
        })

        val tvMusicVol = findViewById<TextView>(R.id.tvMusicVolLabel)
        val seekMusicVol = findViewById<SeekBar>(R.id.seekMusicVol)
        val curVolPct = (config.optDouble("musicVolume", 0.45) * 100).toInt().coerceIn(0, 100)
        seekMusicVol.progress = curVolPct
        tvMusicVol.text = "Music Volume: $curVolPct%"
        seekMusicVol.setOnSeekBarChangeListener(simpleSeekListener { p ->
            tvMusicVol.text = "Music Volume: $p%"
            updateConfig("musicVolume", p / 100.0)
        })

        val switchSkyline = findViewById<SwitchMaterial>(R.id.switchSkyline)
        switchSkyline.isChecked = config.optBoolean("showSkyline", true)
        switchSkyline.setOnCheckedChangeListener { _, checked -> updateConfig("showSkyline", checked) }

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
    }

    private fun populateChips(
        group: ChipGroup,
        items: List<Pair<String, String>>,
        selectedKey: String,
        onSelect: (String) -> Unit
    ) {
        group.removeAllViews()
        val bgStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.parseColor("#2B417A"), Color.parseColor("#111B36"))
        )
        val strokeStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.parseColor("#FFD43B"), Color.parseColor("#2A3E70"))
        )
        val textStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.parseColor("#FFE066"), Color.parseColor("#E2E8F0"))
        )

        items.forEach { (key, label) ->
            val chip = Chip(this).apply {
                text = label
                isCheckable = true
                isChecked = (key == selectedKey)
                chipBackgroundColor = bgStates
                chipStrokeColor = strokeStates
                chipStrokeWidth = 2.6f
                setTextColor(textStates)
                checkedIcon = null
                setOnClickListener {
                    bounceTap(it)
                    onSelect(key)
                }
            }
            group.addView(chip)
        }
    }

    private fun updateConfig(key: String, value: Any) {
        config.put(key, value)
        OrbiConfig.saveSettingsObj(this, config)
        previewStage.applyConfigJson(config.toString())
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
                Toast.makeText(
                    this,
                    "Long-press Home Screen → Wallpapers → Live Wallpapers → ORBI",
                    Toast.LENGTH_LONG
                ).show()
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
        previewStage.setPreviewActive(true)

        val rel = pendingRelease
        if (downloadStartedExternally && rel != null) {
            val actualCode = OrbiUpdater.getCurrentVersionCode(this)
            val actualName = OrbiUpdater.getCurrentVersionName(this)
            if (actualCode < rel.versionCode) {
                findViewById<TextView>(R.id.tvUpdateStatus).apply {
                    visibility = View.VISIBLE
                    text = "ℹ️ Still on v$actualName — open browser Downloads to install v${rel.versionName}."
                }
            }
        }
    }

    override fun onPause() {
        previewStage.setPreviewActive(false)
        super.onPause()
    }
}
