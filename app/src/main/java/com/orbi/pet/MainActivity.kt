package com.orbi.pet

import android.Manifest
import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private companion object {
        const val REQ_COARSE_LOCATION = 404
    }

    private lateinit var previewStage: OrbiPreviewView
    private lateinit var tvLiveStatus: TextView
    private lateinit var tvWeatherDetail: TextView
    private lateinit var config: JSONObject
    private lateinit var currentWeather: OrbiWeatherEngine.WeatherState

    private var pendingRelease: OrbiUpdater.ReleaseInfo? = null
    private var downloadStartedExternally = false

    private val worldOptions = listOf(
        "auto" to "✨ Auto (Smart)",
        "classic_orb" to "🟡 Orbi Classic",
        "garden" to "🌿 Garden Park",
        "city" to "🏙️ 3D City",
        "beach" to "🏖️ Summer Beach",
        "ocean" to "🌊 Ocean Reef",
        "temple" to "🛕 Mandir"
    )

    private val routineOptions = listOf(
        "auto" to "🕒 Live Clock",
        "chai_morning" to "☕ Morning Chai",
        "exercise" to "🤸 Exercise",
        "garden_walk" to "🌿 Garden Walk",
        "lunch" to "🍱 Lunch",
        "play" to "⚽ Playtime",
        "chai_evening" to "🍵 Evening Chai",
        "stroll" to "🌆 Stroll",
        "relax" to "📖 Relax",
        "sleep" to "😴 Sleep"
    )

    private val ecoOptions = listOf(
        "auto" to "🤖 Auto Cool",
        "eco" to "🔋 Ultra Eco",
        "balanced" to "⚖️ Balanced",
        "smooth" to "✨ Smooth Max"
    )

    private val deityOptions = listOf(
        "ganesh" to "Shree Ganesh Ji",
        "shiv" to "Shiv Ji",
        "narayan" to "Shree Narayan",
        "krishna" to "Shree Krishna",
        "ram" to "Shree Ram",
        "durga" to "Maa Durga",
        "lakshmi" to "Maa Lakshmi",
        "hanuman" to "Hanuman Ji",
        "saraswati" to "Maa Saraswati"
    )

    private val templePhaseOptions = listOf(
        "auto" to "🕒 Live Time",
        "darshan" to "🙏 Darshan",
        "morning" to "🌅 Subah Aarti",
        "bhog" to "🍛 Dopahar Bhog",
        "sandhya" to "🪔 Sandhya Aarti",
        "night" to "🌙 Raat Prasad",
        "shayan" to "😴 Shayan"
    )

    private val templeEffectOptions = listOf(
        "ask" to "❓ Aarti par puchho",
        "on" to "🔔 Effects On",
        "off" to "🔇 Effects Off"
    )

    private val pickTemplePhoto =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) saveTemplePhoto(uri)
        }

    private val categoryOptions = listOf(
        "animals" to "🐾 Orbi & Animals",
        "birds" to "🦜 Birds Pack",
        "ocean" to "🐠 Fishes & Ocean"
    )

    private val animalsList = listOf(
        "orbi" to "🟡 Orbi",
        "dog" to "🐶 Doggy",
        "cat" to "🐱 Kitty",
        "bunny" to "🐰 Bunny",
        "panda" to "🐼 Panda",
        "fox" to "🦊 Fox",
        "bear" to "🐻 Bear",
        "frog" to "🐸 Frog",
        "alien" to "👾 Alien"
    )

    private val birdsList = listOf(
        "bird" to "🐦 Sparrow",
        "owl" to "🦉 Owl",
        "parrot" to "🦜 Parrot",
        "peacock" to "🦚 Peacock",
        "eagle" to "🦅 Eagle",
        "penguin" to "🐧 Penguin"
    )

    private val oceanList = listOf(
        "clownfish" to "🐠 Clownfish",
        "goldfish" to "🐟 Goldfish",
        "jellyfish" to "🪼 Jellyfish",
        "dolphin" to "🐬 Dolphin"
    )

    private val allPetsMap: Map<String, String> by lazy {
        (animalsList + birdsList + oceanList).toMap()
    }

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

    private val weatherModeOptions = listOf(
        "live" to "📡 Live Sync",
        "sunny" to "☀️ Sunny",
        "cloudy" to "☁️ Cloudy",
        "rain" to "🌧️ Rain",
        "storm" to "⛈️ Storm",
        "snow" to "❄️ Snow",
        "fog" to "🌫️ Fog"
    )

    private val seasonOptions = listOf(
        "auto" to "🕒 Auto",
        "spring" to "🌸 Spring",
        "summer" to "☀️ Summer",
        "monsoon" to "🌧️ Monsoon",
        "winter" to "❄️ Winter"
    )

    private val uiStyleOptions = listOf(
        "classic" to "💛 Classic v4.2",
        "hybrid" to "✨ Hybrid Mix",
        "modern" to "🧊 Modern 3D"
    )

    private val fxStyleOptions = listOf(
        "mix" to "🎆 Mix FX",
        "vector" to "💫 Vector",
        "classic" to "😍 Emoji Pops"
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
        "auto" to "🕒 Auto",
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

    private val musicOptions = listOf(
        "auto" to "🌦️ Auto (Weather)",
        "off" to "🔇 Off",
        "rain" to "🌧️ Rain",
        "lofi" to "🎹 Lo-Fi",
        "crickets" to "🦗 Night",
        "musicbox" to "🎵 Chimes"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applySystemInsets()

        config = OrbiConfig.getSettingsObj(this)
        currentWeather = OrbiWeatherEngine.loadCachedState(this)
        previewStage = findViewById(R.id.previewStage)
        tvLiveStatus = findViewById(R.id.tvLiveStatus)
        tvWeatherDetail = findViewById(R.id.tvWeatherDetail)

        previewStage.onMusicPillActivated = { mode ->
            runOnUiThread {
                config.put("musicMode", mode)
                OrbiConfig.saveSettingsObj(this, config)
                populateChips(findViewById(R.id.chipGroupMusic), musicOptions, mode) {
                    updateConfig("musicMode", it)
                }
                Toast.makeText(this, "🎵 Ambient music turned ON ($mode)!", Toast.LENGTH_SHORT).show()
            }
        }

        previewStage.onTempleSoundAnswer = { key, yes ->
            config.put("templeAnswerKey", key)
            config.put("templeAnswerYes", yes)
            OrbiConfig.saveSettingsObj(this, config)
            previewStage.applyConfigJson(config.toString())
        }

        previewStage.applyConfigJson(config.toString())
        previewStage.applyWeatherState(currentWeather)

        findViewById<View>(R.id.btnHelp).setOnClickListener {
            bounceTap(it)
            showHelpDialog()
        }

        setupTabs()
        setupControls()
        setupTempleUi()
        setupWeatherUi()
        setupInAppUpdater()
        refreshBadges()

        // Silently fetch live weather if stale (>45 min)
        OrbiWeatherEngine.maybeRefresh(this, force = false) { fresh ->
            if (fresh != null) {
                currentWeather = fresh
                previewStage.applyWeatherState(fresh)
                refreshBadges()
            }
        }
    }

    private fun setupTabs() {
        val tabs = listOf(
            findViewById<TextView>(R.id.tabBtnPets),
            findViewById<TextView>(R.id.tabBtnWeather),
            findViewById<TextView>(R.id.tabBtnLook),
            findViewById<TextView>(R.id.tabBtnAudio)
        )
        val panels = listOf(
            findViewById<View>(R.id.panelPets),
            findViewById<View>(R.id.panelWeather),
            findViewById<View>(R.id.panelLook),
            findViewById<View>(R.id.panelAudio)
        )

        fun selectTab(index: Int) {
            for (i in tabs.indices) {
                val active = (i == index)
                panels[i].visibility = if (active) View.VISIBLE else View.GONE
                tabs[i].setBackgroundResource(if (active) R.drawable.bg_tab_active else 0)
                tabs[i].setTextColor(Color.parseColor(if (active) "#FFD43B" else "#94A3B8"))
            }
        }

        tabs.forEachIndexed { idx, tv ->
            tv.setOnClickListener {
                bounceTap(it)
                selectTab(idx)
            }
        }
        selectTab(0)
    }

    private fun bounceTap(view: View) {
        view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(75L).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
        }.start()
    }

    private fun refreshBadges() {
        val petKey = config.optString("petType", "orbi")
        val petLabel = allPetsMap[petKey] ?: "🟡 Orbi"
        val wOv = config.optString("weatherOverride", "live")
        val effCond = if (wOv == "live") currentWeather.condition else wOv
        val emoji = OrbiWeatherEngine.conditionEmoji(effCond)
        val tempTxt = if (wOv == "live" && currentWeather.isLiveFetch) " ${currentWeather.tempC.toInt()}°C" else ""
        val world = config.optString("worldTheme", "auto")
        val inTemple = world == "temple"
        val inClassicOrb = world == "classic_orb"
        val deityKey = config.optString("templeDeity", "ganesh")
        val deityLabel = deityOptions.firstOrNull { it.first == deityKey }?.second ?: "Mandir"
        tvLiveStatus.text = when {
            inClassicOrb -> "🟡 Orbi Classic • Zero Clutter"
            inTemple -> "🛕 $deityLabel • $emoji$tempTxt"
            else -> "$petLabel • $emoji$tempTxt"
        }

        val sOv = config.optString("seasonOverride", "auto")
        val effSeason = if (sOv == "auto") currentWeather.season else sOv
        val timeText = if (currentWeather.updatedAtMs > 0L) {
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(currentWeather.updatedAtMs))
        } else {
            "Not synced yet"
        }
        val modeNote = if (wOv == "live") "Live Sync" else "Preview: ${OrbiWeatherEngine.conditionLabel(wOv)}"
        tvWeatherDetail.text =
            "📍 ${currentWeather.cityLabel} • $emoji ${OrbiWeatherEngine.conditionLabel(effCond)} (${currentWeather.tempC.toInt()}°C)\n" +
                "Season: ${OrbiWeatherEngine.seasonLabel(effSeason)} • $modeNote\n" +
                "Last updated: $timeText"
    }

    private fun applySystemInsets() {
        val topBar = findViewById<View>(R.id.topBar)
        val bottomDock = findViewById<View>(R.id.bottomDock)
        val baseTopPad = topBar.paddingTop
        val baseBottomPad = bottomDock.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootContainer)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.setPadding(topBar.paddingLeft, baseTopPad + bars.top, topBar.paddingRight, topBar.paddingBottom)
            bottomDock.setPadding(bottomDock.paddingLeft, bottomDock.paddingTop, bottomDock.paddingRight, baseBottomPad + bars.bottom)
            insets
        }
    }

    private fun showHelpDialog() {
        val compat = OrbiPerformanceProfile.androidCompatSummary()
        val helpMessage = """
            ✨ ORBI v5.0.0 (Living Devotion & Daily Companion):
            • Active Mode: $compat
            • Mandir Darshan: 9 Deities ab aapke touch ko dekhte hain, sar jhukate hain, aur Abhaya Ashirwad mudra + Pushpa Varsha dete hain!
            • Subah 6:00 AM Aarti: Samay hote hi saare diye jalte hain, ghanti bajti hai, aur Bhagwan aarti thali dekhte hue muskurate hain.
            • Daily Routines: Subah Chai ☕, Exercise 🤸, Garden Walk 🌿, Dopahar Lunch 🍱, Playtime ⚽, Shaam ki Chai 🍵 aur Sleep 😴!
            • Friend Meetups: Doosra character beech-beech mein aakar milta hai, wave karta hai aur chala jaata hai (ya "👋 Friend" button dabayein!).
            • Battery & Heating Guard: Idle mein ~15-26 FPS, Sleep mein ~6-10 FPS, screen off par 0% CPU. Android 8.0 se Android 17+ tak compatible!

            ─────────────────────

            🛠️ Troubleshooting:
            1. Agar wallpaper kabhi ruke, neeche golden "Set ORBI as Live Wallpaper" button phir se dabayein.
            2. Battery Saver mein Ultra Eco mode phone ko bilkul thanda rakhta hai.
            3. Smooth Max mode sirf plugged-in ya flagship phones/tablets ke liye chunein.
        """.trimIndent()

        MaterialAlertDialogBuilder(this)
            .setTitle("❓ Help & Troubleshooting")
            .setMessage(helpMessage)
            .setNeutralButton("App Battery Settings") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    })
                } catch (_: Exception) {
                    Toast.makeText(this, "Settings → Apps → ORBI → Battery → Unrestricted", Toast.LENGTH_LONG).show()
                }
            }
            .setPositiveButton("Got It", null)
            .show()
    }

    private fun setupWeatherUi() {
        val etCity = findViewById<EditText>(R.id.etCitySearch)
        val btnSearch = findViewById<Button>(R.id.btnSearchCity)
        val btnRefresh = findViewById<View>(R.id.btnRefreshWeather)
        val btnGps = findViewById<Button>(R.id.btnUseGps)

        fun runCitySearch() {
            val q = etCity.text?.toString()?.trim().orEmpty()
            if (q.length < 2) {
                Toast.makeText(this, "Type at least 2 letters of city name", Toast.LENGTH_SHORT).show()
                return
            }
            btnSearch.isEnabled = false
            btnSearch.text = "..."
            OrbiWeatherEngine.searchCity(q) { matches ->
                btnSearch.isEnabled = true
                btnSearch.text = "Find"
                if (matches.isEmpty()) {
                    Toast.makeText(this, "City not found — check internet or spelling", Toast.LENGTH_SHORT).show()
                    return@searchCity
                }
                val labels = matches.map { it.displayLabel() }.toTypedArray()
                MaterialAlertDialogBuilder(this)
                    .setTitle("Select Your City")
                    .setItems(labels) { _, which ->
                        val picked = matches[which]
                        config.put("cityName", picked.name)
                        config.put("cityLat", picked.lat)
                        config.put("cityLon", picked.lon)
                        config.put("weatherOverride", "live")
                        OrbiConfig.saveSettingsObj(this, config)
                        populateChips(findViewById(R.id.chipGroupWeather), weatherModeOptions, "live") {
                            updateConfig("weatherOverride", it)
                            refreshBadges()
                        }
                        previewStage.applyConfigJson(config.toString())
                        OrbiWeatherEngine.maybeRefresh(this, force = true) { fresh ->
                            if (fresh != null) {
                                currentWeather = fresh
                                previewStage.applyWeatherState(fresh)
                                refreshBadges()
                                Toast.makeText(this, "Synced weather for ${picked.name}!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this, "City saved! Weather will sync when online.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .show()
            }
        }

        btnSearch.setOnClickListener { runCitySearch() }
        etCity.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                runCitySearch()
                true
            } else false
        }

        btnRefresh.setOnClickListener {
            bounceTap(it)
            Toast.makeText(this, "Updating live weather...", Toast.LENGTH_SHORT).show()
            OrbiWeatherEngine.maybeRefresh(this, force = true) { fresh ->
                if (fresh != null) {
                    currentWeather = fresh
                    previewStage.applyWeatherState(fresh)
                    refreshBadges()
                    Toast.makeText(this, "Updated: ${OrbiWeatherEngine.conditionLabel(fresh.condition)} (${fresh.tempC.toInt()}°C)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Offline — using saved weather cache", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnGps.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                fetchCoarseLocationAndSync()
            } else {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), REQ_COARSE_LOCATION)
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_COARSE_LOCATION && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            fetchCoarseLocationAndSync()
        } else if (requestCode == REQ_COARSE_LOCATION) {
            Toast.makeText(this, "No problem! Type your city name above instead.", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchCoarseLocationAndSync() {
        try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
            val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            if (loc == null) {
                Toast.makeText(this, "Location unavailable — type city name above.", Toast.LENGTH_SHORT).show()
                return
            }
            config.put("cityName", "My Location")
            config.put("cityLat", loc.latitude)
            config.put("cityLon", loc.longitude)
            config.put("weatherOverride", "live")
            OrbiConfig.saveSettingsObj(this, config)
            previewStage.applyConfigJson(config.toString())
            OrbiWeatherEngine.maybeRefresh(this, force = true) { fresh ->
                if (fresh != null) {
                    currentWeather = fresh
                    previewStage.applyWeatherState(fresh)
                    refreshBadges()
                    Toast.makeText(this, "Live location weather synced!", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Could not read location — use City Search.", Toast.LENGTH_SHORT).show()
        }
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
            Toast.makeText(this, "🎉 Updated to ORBI v$currentVerName!", Toast.LENGTH_LONG).show()
        }

        fun runCheck(manual: Boolean) {
            if (manual) btnCheckUpdate.text = "Checking..."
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
                        val msg = if (isOffline) "Offline — ORBI keeps running normally!" else "You're on the latest version (v$installedNow) ✅"
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        btnCheckUpdate.setOnClickListener { bounceTap(it); runCheck(manual = true) }
        btnUpdateLater.setOnClickListener {
            cardUpdate.visibility = View.GONE
            pendingRelease?.let { btnCheckUpdate.text = "🔔 v${it.versionName}" }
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
        findViewById<View>(R.id.btnSetWallpaper).setOnClickListener { bounceTap(it); openLiveWallpaperPicker() }
        findViewById<View>(R.id.btnPreviewCycle).setOnClickListener { bounceTap(it); previewStage.triggerDemoTrick() }

        findViewById<View>(R.id.btnMoodHappy).setOnClickListener { bounceTap(it); previewStage.triggerQuickMood("happy") }
        findViewById<View>(R.id.btnMoodLove).setOnClickListener {
            bounceTap(it)
            val action = if (config.optString("worldTheme", "auto") == "classic_orb") "chai" else "love"
            previewStage.triggerQuickMood(action)
        }
        findViewById<View>(R.id.btnMoodFlip).setOnClickListener { bounceTap(it); previewStage.triggerQuickMood("flip") }
        findViewById<View>(R.id.btnMoodSleep).setOnClickListener { bounceTap(it); previewStage.triggerQuickMood("sleep") }
        findViewById<View>(R.id.btnMoodFriend).setOnClickListener { bounceTap(it); previewStage.triggerFriendMeetup() }

        populateChips(findViewById(R.id.chipGroupWorld), worldOptions, config.optString("worldTheme", "auto")) {
            updateConfig("worldTheme", it)
            refreshTempleVisibility()
            refreshBadges()
        }

        val switchClassicPreviewAudio = findViewById<SwitchMaterial>(R.id.switchClassicPreviewAudio)
        switchClassicPreviewAudio.isChecked = config.optBoolean("classicPreviewAudio", false)
        switchClassicPreviewAudio.setOnCheckedChangeListener { _, checked ->
            updateConfig("classicPreviewAudio", checked)
            if (checked) {
                Toast.makeText(this, "Preview sound ON — Home screen wallpaper hamesha silent rahega.", Toast.LENGTH_SHORT).show()
            }
        }

        populateChips(findViewById(R.id.chipGroupRoutine), routineOptions, config.optString("routineOverride", "auto")) {
            updateConfig("routineOverride", it)
        }
        val switchEnableMeetups = findViewById<SwitchMaterial>(R.id.switchEnableMeetups)
        switchEnableMeetups.isChecked = config.optBoolean("enableMeetups", true)
        switchEnableMeetups.setOnCheckedChangeListener { _, checked -> updateConfig("enableMeetups", checked) }

        val switchAutoGarden = findViewById<SwitchMaterial>(R.id.switchAutoGarden)
        switchAutoGarden.isChecked = config.optBoolean("autoGardenRoutine", true)
        switchAutoGarden.setOnCheckedChangeListener { _, checked -> updateConfig("autoGardenRoutine", checked) }

        val tvEcoSummary = findViewById<TextView>(R.id.tvEcoSummary)
        tvEcoSummary.text = "Device Mode: ${OrbiPerformanceProfile.androidCompatSummary()}"
        populateChips(findViewById(R.id.chipGroupEcoMode), ecoOptions, config.optString("ecoMode", "auto")) {
            updateConfig("ecoMode", it)
            OrbiPerformanceProfile.setUserPreference(it)
            tvEcoSummary.text = "Device Mode: ${OrbiPerformanceProfile.androidCompatSummary()}"
        }

        val initialPet = config.optString("petType", "orbi")
        val initialCat = OrbiConfig.getPetCategory(initialPet)
        fun refreshPetRow(cat: String, selectedPet: String) {
            val list = when (cat) {
                "birds" -> birdsList
                "ocean" -> oceanList
                else -> animalsList
            }
            val safeSel = if (list.any { it.first == selectedPet }) selectedPet else list.first().first
            populateChips(findViewById(R.id.chipGroupPet), list, safeSel) {
                updateConfig("petType", it)
                config.put("petCategory", cat)
                OrbiConfig.saveSettingsObj(this, config)
                refreshBadges()
            }
            if (safeSel != selectedPet) {
                updateConfig("petType", safeSel)
                refreshBadges()
            }
        }

        populateChips(findViewById(R.id.chipGroupCategory), categoryOptions, initialCat) { cat ->
            config.put("petCategory", cat)
            OrbiConfig.saveSettingsObj(this, config)
            refreshPetRow(cat, config.optString("petType", "orbi"))
        }
        refreshPetRow(initialCat, initialPet)

        val switchOrbiLimbs = findViewById<SwitchMaterial>(R.id.switchOrbiLimbs)
        switchOrbiLimbs.isChecked = config.optBoolean("orbiLimbs", true)
        switchOrbiLimbs.setOnCheckedChangeListener { _, checked -> updateConfig("orbiLimbs", checked) }

        val switchFullBodyRoam = findViewById<SwitchMaterial>(R.id.switchFullBodyRoam)
        switchFullBodyRoam.isChecked = config.optBoolean("fullBodyRoam", true)
        switchFullBodyRoam.setOnCheckedChangeListener { _, checked -> updateConfig("fullBodyRoam", checked) }

        populateChips(findViewById(R.id.chipGroupGender), genderOptions, config.optString("gender", "neutral")) {
            updateConfig("gender", it)
        }
        populateChips(findViewById(R.id.chipGroupVibe), vibeOptions, config.optString("vibe", "cute")) {
            updateConfig("vibe", it)
        }

        populateChips(findViewById(R.id.chipGroupWeather), weatherModeOptions, config.optString("weatherOverride", "live")) {
            updateConfig("weatherOverride", it)
            refreshBadges()
        }
        populateChips(findViewById(R.id.chipGroupSeason), seasonOptions, config.optString("seasonOverride", "auto")) {
            updateConfig("seasonOverride", it)
            refreshBadges()
        }
        val switchAutoSummerBeach = findViewById<SwitchMaterial>(R.id.switchAutoSummerBeach)
        switchAutoSummerBeach.isChecked = config.optBoolean("autoSummerBeach", true)
        switchAutoSummerBeach.setOnCheckedChangeListener { _, checked -> updateConfig("autoSummerBeach", checked) }

        val switchWeatherNudge = findViewById<SwitchMaterial>(R.id.switchWeatherNudge)
        switchWeatherNudge.isChecked = config.optBoolean("weatherAudioNudge", true)
        switchWeatherNudge.setOnCheckedChangeListener { _, checked -> updateConfig("weatherAudioNudge", checked) }

        populateChips(findViewById(R.id.chipGroupUiStyle), uiStyleOptions, config.optString("uiStyle", "hybrid")) {
            updateConfig("uiStyle", it)
            val label = when (it) {
                "classic" -> "Classic v4.2: Smooth round pet, calm skyline & pure floaty emojis!"
                "modern" -> "Modern 3D: Full-body roaming, sculpted rim light & crisp skyline!"
                else -> "Hybrid Mix: Best of v4.2 calm glow + 3D world!"
            }
            Toast.makeText(this, label, Toast.LENGTH_SHORT).show()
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

        populateChips(findViewById(R.id.chipGroupSkin), skinOptions, config.optString("skin", "natural")) {
            updateConfig("skin", it)
        }
        populateChips(findViewById(R.id.chipGroupAccessory), accessoryOptions, config.optString("accessory", "auto")) {
            updateConfig("accessory", it)
        }
        populateChips(findViewById(R.id.chipGroupSky), skyOptions, config.optString("skyMode", "auto")) {
            updateConfig("skyMode", it)
        }
        populateChips(findViewById(R.id.chipGroupEnergy), energyOptions, config.optString("energy", "normal")) {
            updateConfig("energy", it)
        }

        val switchSkyline = findViewById<SwitchMaterial>(R.id.switchSkyline)
        switchSkyline.isChecked = config.optBoolean("showSkyline", true)
        switchSkyline.setOnCheckedChangeListener { _, checked -> updateConfig("showSkyline", checked) }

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
        val curPos = config.optDouble("posY", 0.56)
        seekPosY.progress = ((curPos - 0.32) * 100).toInt().coerceIn(0, 40)
        seekPosY.setOnSeekBarChangeListener(simpleSeekListener { p ->
            updateConfig("posY", 0.32 + (p / 100.0))
        })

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

        populateChips(findViewById(R.id.chipGroupMusic), musicOptions, config.optString("musicMode", "off")) {
            updateConfig("musicMode", it)
        }
        val tvMusicVol = findViewById<TextView>(R.id.tvMusicVolLabel)
        val seekMusicVol = findViewById<SeekBar>(R.id.seekMusicVol)
        val curVolPct = (config.optDouble("musicVolume", 0.45) * 100).toInt().coerceIn(0, 100)
        seekMusicVol.progress = curVolPct
        tvMusicVol.text = "Music Volume: $curVolPct%"
        seekMusicVol.setOnSeekBarChangeListener(simpleSeekListener { p ->
            tvMusicVol.text = "Music Volume: $p%"
            updateConfig("musicVolume", p / 100.0)
        })
    }

    // ---------------------------------------------------------------- Devotion Temple

    private fun setupTempleUi() {
        populateChips(findViewById(R.id.chipGroupDeity), deityOptions, config.optString("templeDeity", "ganesh")) {
            updateConfig("templeDeity", it)
            refreshBadges()
        }
        populateChips(findViewById(R.id.chipGroupTemplePhase), templePhaseOptions, config.optString("templePhase", "auto")) {
            updateConfig("templePhase", it)
        }
        populateChips(findViewById(R.id.chipGroupTempleFx), templeEffectOptions, config.optString("templeEffects", "ask")) {
            updateConfig("templeEffects", it)
        }

        // each slider moves in 30 minute steps
        bindTimeSeek(R.id.seekTempleMorning, R.id.tvTempleMorning, "templeMorning", "🌅 Subah Aarti", 240, OrbiTempleScene.DEFAULT_MORNING)
        bindTimeSeek(R.id.seekTempleNoon, R.id.tvTempleNoon, "templeNoon", "🍛 Dopahar Bhog", 660, OrbiTempleScene.DEFAULT_NOON)
        bindTimeSeek(R.id.seekTempleEvening, R.id.tvTempleEvening, "templeEvening", "🪔 Sandhya Aarti", 1020, OrbiTempleScene.DEFAULT_EVENING)
        bindTimeSeek(R.id.seekTempleShayan, R.id.tvTempleShayan, "templeShayan", "😴 Shayan (parda)", 1200, OrbiTempleScene.DEFAULT_SHAYAN)

        findViewById<View>(R.id.btnTemplePhoto).setOnClickListener {
            bounceTap(it)
            try {
                pickTemplePhoto.launch("image/*")
            } catch (_: Exception) {
                Toast.makeText(this, "Gallery app nahi mila", Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<View>(R.id.btnTemplePhotoRemove).setOnClickListener {
            bounceTap(it)
            val deity = config.optString("templeDeity", "ganesh")
            OrbiTempleScene.photoFile(filesDir, deity).delete()
            updateConfig("templePhotoStamp", System.currentTimeMillis())
            Toast.makeText(this, "Wapas ORBI wali art lag gayi", Toast.LENGTH_SHORT).show()
        }
        refreshTempleVisibility()
    }

    private fun bindTimeSeek(seekId: Int, labelId: Int, key: String, title: String, minMinute: Int, def: Int) {
        val seek = findViewById<SeekBar>(seekId)
        val label = findViewById<TextView>(labelId)
        val current = config.optInt(key, def)
        seek.progress = ((current - minMinute) / 30).coerceIn(0, seek.max)
        label.text = "$title: ${formatMinutes(current)}"
        seek.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val minutes = minMinute + p * 30
            label.text = "$title: ${formatMinutes(minutes)}"
            updateConfig(key, minutes)
        })
    }

    private fun formatMinutes(total: Int): String {
        val h = (total / 60) % 24
        val m = total % 60
        val ampm = if (h >= 12) "PM" else "AM"
        val hh = if (h % 12 == 0) 12 else h % 12
        return String.format(Locale.US, "%d:%02d %s", hh, m, ampm)
    }

    private fun refreshTempleVisibility() {
        val world = config.optString("worldTheme", "auto")
        val inTemple = world == "temple"
        val inClassicOrb = world == "classic_orb"
        findViewById<View>(R.id.cardTemple).visibility = if (inTemple) View.VISIBLE else View.GONE
        findViewById<View>(R.id.cardOrbiClassic).visibility = if (inClassicOrb) View.VISIBLE else View.GONE
        findViewById<View>(R.id.cardRoutine).visibility = if (inTemple || inClassicOrb) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvPreviewHint).text = when {
            inClassicOrb -> "Tap & Drag Gaze • 2× Bounce"
            inTemple -> "Tap Deity, Bell & Diya"
            else -> "Tap Eyes • 2× Flip"
        }
        findViewById<TextView>(R.id.btnPreviewCycle).text = when {
            inClassicOrb -> "✨ Bounce"
            inTemple -> "🌸 Pushpa Varsha"
            else -> "🎭 Test Trick"
        }
        findViewById<TextView>(R.id.btnMoodHappy).text = when {
            inClassicOrb -> "😊 Smile"
            inTemple -> "🌸 Pushpa"
            else -> "😊 Happy"
        }
        findViewById<TextView>(R.id.btnMoodLove).text = when {
            inClassicOrb -> "☕ Chai"
            inTemple -> "🪔 Deep"
            else -> "💖 Love"
        }
        findViewById<TextView>(R.id.btnMoodFlip).text = when {
            inClassicOrb -> "🔄 Spin"
            inTemple -> "🔔 Ghanti"
            else -> "🤸 Flip"
        }
        findViewById<TextView>(R.id.btnMoodSleep).text = when {
            inClassicOrb -> "😴 Sleep"
            inTemple -> "🌙 Parda"
            else -> "😴 Sleep"
        }
        findViewById<TextView>(R.id.btnMoodFriend).text = when {
            inClassicOrb -> "🍪 Munch"
            inTemple -> "🙏 Aarti"
            else -> "👋 Friend"
        }
    }

    /** Copies the chosen image into private storage, downscaled safely on Android 8.0 → 17+. */
    private fun saveTemplePhoto(uri: Uri) {
        val deity = config.optString("templeDeity", "ganesh")
        Thread {
            var ok = false
            try {
                val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val longest = maxOf(info.size.width, info.size.height)
                        if (longest > 1200) {
                            val k = 1200f / longest
                            decoder.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt())
                        }
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    // Android 8.0 / 8.1 (API 26–27) safe downsampling fallback
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    val longest = maxOf(bounds.outWidth, bounds.outHeight)
                    while (longest / sample > 1200) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                }
                if (bmp != null) {
                    OrbiTempleScene.photoFile(filesDir, deity).outputStream().use {
                        ok = bmp.compress(Bitmap.CompressFormat.PNG, 95, it)
                    }
                    bmp.recycle()
                }
            } catch (_: Exception) {
            }
            runOnUiThread {
                if (ok) {
                    updateConfig("templePhotoStamp", System.currentTimeMillis())
                    Toast.makeText(this, "🖼️ Photo mandir mein lag gayi", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Ye photo load nahi ho payi", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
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
            intArrayOf(Color.parseColor("#2A3B6E"), Color.parseColor("#131C36"))
        )
        val strokeStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.parseColor("#FFD43B"), Color.parseColor("#24335C"))
        )
        val textStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.parseColor("#FFD43B"), Color.parseColor("#E2E8F0"))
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
            startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(this@MainActivity, OrbiWallpaperService::class.java)
                )
            })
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
        // The home screen wallpaper may have saved changes (music pill, aarti answer)
        // while this screen was in the background, so reload before editing anything.
        config = OrbiConfig.getSettingsObj(this)
        populateChips(findViewById(R.id.chipGroupMusic), musicOptions, config.optString("musicMode", "off")) {
            updateConfig("musicMode", it)
        }
        previewStage.applyConfigJson(config.toString())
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
