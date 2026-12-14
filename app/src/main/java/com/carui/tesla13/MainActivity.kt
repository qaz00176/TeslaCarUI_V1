package com.carui.tesla13

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.carui.tesla13.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class AppEntry(
    val label: String,
    val packageName: String,
    val icon: Drawable
)

data class AppPreset(
    val id: String,
    val label: String,
    val packages: List<String>,
    val keywords: List<String>
)

class MainActivity : AppCompatActivity(), LocationListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var locationManager: LocationManager
    private lateinit var audioManager: AudioManager
    private lateinit var prefs: SharedPreferences
    private lateinit var canbusReceiver: CanbusReceiver

    private var isDimMode = false
    private var isSplitPageMode = false
    private var isChristmasMode = false
    private var brightnessPct = 80
    private var volumePct = 60
    private var lastSpeedKmh = 0f
    private var installedApps: List<AppEntry> = emptyList()
    private var pendingCustomSlotIndex: Int? = null

    private val mapPresets = listOf(
        AppPreset(
            "google_maps", "Google 地圖",
            listOf("com.google.android.apps.maps"),
            listOf("maps", "google 地圖", "地圖")
        ),
        AppPreset(
            "naviking", "導航王",
            listOf("com.kingwaytek.naviking3d", "com.kingwaytek", "com.kingwaytek.naviking", "com.kingwaytek.naviking.a5"),
            listOf("導航王", "naviking", "kingwaytek")
        ),
        AppPreset(
            "amap", "高德地圖",
            listOf("com.autonavi.minimap", "com.autonavi.amapauto"),
            listOf("高德", "amap", "autonavi")
        )
    )

    private val musicPresets = listOf(
        AppPreset(
            "yt_music", "YT Music",
            listOf("com.google.android.apps.youtube.music"),
            listOf("yt music", "youtube music")
        ),
        AppPreset(
            "spotify", "Spotify",
            listOf("com.spotify.music", "com.spotify.lite"),
            listOf("spotify")
        ),
        AppPreset(
            "kkbox", "KKBOX",
            listOf("com.skysoft.kkbox.android"),
            listOf("kkbox")
        )
    )

    private val mediaMetadataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val track = intent.getStringExtra("track")
            val artist = intent.getStringExtra("artist")
            val album = intent.getStringExtra("album")
            if (!track.isNullOrBlank()) {
                binding.tvMediaTitle.text = track
                binding.tvMediaStatus.text = when {
                    !artist.isNullOrBlank() && !album.isNullOrBlank() -> "$artist · $album"
                    !artist.isNullOrBlank() -> artist
                    else -> getActiveMusicPreset().label
                }
            }
            if (intent.hasExtra("playing")) {
                val isPlaying = intent.getBooleanExtra("playing", false)
                binding.btnMediaPlayPause.text = if (isPlaying) "⏸" else "▶"
            }
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            startGpsUpdates()
        } else {
            binding.tvGpsStatus.text = getString(R.string.gps_no_perm)
            binding.tvGpsStatus.setTextColor(ContextCompat.getColor(this, R.color.status_red))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences("tesla_car_ui_prefs", Context.MODE_PRIVATE)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        setupCanbusReceiver()
        enableImmersiveMode()
        setupDateDisplay()
        loadInstalledApps()
        setupButtons()
        applyChristmasTheme(prefs.getBoolean("christmas_mode", false))
        refreshMapAndMusicButtons()
        refreshCustomShortcuts()
        refreshBrightnessAndVolume()
        updateWifiAndBtStatus()
        checkLocationPermission()
    }

    private fun setupCanbusReceiver() {
        canbusReceiver = CanbusReceiver { state ->
            state.doorFl?.let { binding.cx5VehicleView.doorFlOpen = it }
            state.doorFr?.let { binding.cx5VehicleView.doorFrOpen = it }
            state.doorRl?.let { binding.cx5VehicleView.doorRlOpen = it }
            state.doorRr?.let { binding.cx5VehicleView.doorRrOpen = it }
            state.doorTrunk?.let { binding.cx5VehicleView.doorTrunkOpen = it }
            state.headlightsOn?.let { binding.cx5VehicleView.headlightsOn = it }
            state.brakeLightsOn?.let { binding.cx5VehicleView.brakeLightsOn = it }
            state.turnLeftOn?.let { binding.cx5VehicleView.turnLeftOn = it }
            state.turnRightOn?.let { binding.cx5VehicleView.turnRightOn = it }
            state.hazardOn?.let { binding.cx5VehicleView.hazardOn = it }
            state.acLeftTemp?.let {
                binding.tvCanbusAc.text = "CX-5 • 空調 $it"
                binding.tvDockAcTemp.text = "❄ $it"
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val canFilter = CanbusReceiver.createFilter()
        val mediaFilter = IntentFilter().apply {
            addAction("com.android.music.metachanged")
            addAction("com.android.music.playstatechanged")
            addAction("com.spotify.music.metadatachanged")
            addAction("com.google.android.music.metachanged")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(canbusReceiver, canFilter, Context.RECEIVER_EXPORTED)
            registerReceiver(mediaMetadataReceiver, mediaFilter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(canbusReceiver, canFilter)
            registerReceiver(mediaMetadataReceiver, mediaFilter)
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(canbusReceiver)
        unregisterReceiver(mediaMetadataReceiver)
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
        updateWifiAndBtStatus()
    }

    private fun updateWifiAndBtStatus() {
        val activeTint = ColorStateList.valueOf(Color.parseColor("#E2E8F0"))
        val inactiveTint = ColorStateList.valueOf(Color.parseColor("#475569"))

        val wifiConnected = try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (_: Exception) {
            false
        }
        ImageViewCompat.setImageTintList(
            binding.imgWifiStatus,
            if (wifiConnected) activeTint else inactiveTint
        )

        val btEnabled = try {
            val bm = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            bm.adapter?.isEnabled == true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
        ImageViewCompat.setImageTintList(
            binding.imgBtStatus,
            if (btEnabled) activeTint else inactiveTint
        )
    }

    private fun enableImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    private fun setupDateDisplay() {
        val sdf = SimpleDateFormat("M月d日 EEEE", Locale.TRADITIONAL_CHINESE)
        binding.tvDate.text = sdf.format(Date())
    }

    private fun getActiveMapPreset(): AppPreset {
        val savedId = prefs.getString("active_map_id", "naviking")
        return mapPresets.find { it.id == savedId } ?: mapPresets.first()
    }

    private fun getActiveMusicPreset(): AppPreset {
        val savedId = prefs.getString("active_music_id", "yt_music")
        return musicPresets.find { it.id == savedId } ?: musicPresets.first()
    }

    private fun refreshMapAndMusicButtons() {
        val activeMap = getActiveMapPreset()
        val activeMusic = getActiveMusicPreset()
        binding.btnActiveMap.text = "📍 ${activeMap.label} ▼"
        binding.btnActiveMusic.text = "${activeMusic.label} ▼"
        binding.tvMediaTitle.text = "等待音樂播放"
        binding.tvMediaStatus.text = activeMusic.label
    }

    private fun updateTurnSignalButtons() {
        val v = binding.cx5VehicleView
        binding.btnTurnLeft.setTextColor(
            ContextCompat.getColor(this, if (v.turnLeftOn || v.hazardOn) R.color.status_amber else R.color.text_secondary)
        )
        binding.btnTurnRight.setTextColor(
            ContextCompat.getColor(this, if (v.turnRightOn || v.hazardOn) R.color.status_amber else R.color.text_secondary)
        )
        binding.btnHazard.setTextColor(
            ContextCompat.getColor(this, if (v.hazardOn) R.color.status_red else R.color.text_secondary)
        )
    }

    private fun showSwitcherPopup(
        anchor: View,
        presets: List<AppPreset>,
        currentId: String,
        onSelected: (AppPreset) -> Unit
    ) {
        val popupView = LayoutInflater.from(this).inflate(R.layout.popup_app_switcher, null)
        val container = popupView.findViewById<LinearLayout>(R.id.popupContainer)
        val popupWindow = PopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 16f
        }

        presets.forEach { preset ->
            val itemView = LayoutInflater.from(this)
                .inflate(R.layout.item_popup_option, container, false) as TextView
            itemView.text = preset.label
            if (preset.id == currentId) {
                itemView.setBackgroundResource(R.drawable.bg_pill_blue)
            }
            itemView.setOnClickListener {
                onSelected(preset)
                popupWindow.dismiss()
            }
            container.addView(itemView)
        }

        popupWindow.showAsDropDown(anchor, 0, 10)
    }

    private fun showStepControlPopup(
        anchor: View,
        isBrightness: Boolean
    ) {
        val popupView = LayoutInflater.from(this).inflate(R.layout.popup_slider_control, null)
        val btnMinus = popupView.findViewById<TextView>(R.id.btnPopupMinus)
        val tvValue = popupView.findViewById<TextView>(R.id.tvPopupValue)
        val btnPlus = popupView.findViewById<TextView>(R.id.btnPopupPlus)

        fun refreshLabel() {
            tvValue.text = if (isBrightness) "☀ $brightnessPct%" else "🔊 $volumePct%"
        }
        refreshLabel()

        btnMinus.setOnClickListener {
            if (isBrightness) adjustBrightness(-10) else adjustVolumePct(-5)
            refreshLabel()
        }
        btnPlus.setOnClickListener {
            if (isBrightness) adjustBrightness(10) else adjustVolumePct(5)
            refreshLabel()
        }
        tvValue.setOnClickListener {
            if (isBrightness) requestWriteSettingsIfNeeded()
        }

        popupView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val popupW = popupView.measuredWidth
        val popupH = popupView.measuredHeight

        val popupWindow = PopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 18f
        }

        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val xOffset = (loc[0] + anchor.width / 2 - popupW / 2).coerceAtLeast(12)
        val yOffset = (loc[1] - popupH - 12).coerceAtLeast(12)
        popupWindow.showAtLocation(anchor, Gravity.NO_GRAVITY, xOffset, yOffset)
    }

    private fun updateGearIndicator(parked: Boolean) {
        val text = "P  R  N  D"
        val ss = SpannableString(text)
        val muted = Color.parseColor("#475569")
        val activeColor = if (isChristmasMode) Color.parseColor("#FACC15") else Color.WHITE
        ss.setSpan(ForegroundColorSpan(muted), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (parked) {
            ss.setSpan(ForegroundColorSpan(activeColor), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        } else {
            ss.setSpan(ForegroundColorSpan(activeColor), text.length - 1, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        binding.tvGearIndicator.text = ss
    }

    private fun setupButtons() {
        binding.tvGearIndicator.setOnClickListener {
            val nextParked = !binding.cx5VehicleView.isParked
            binding.cx5VehicleView.isParked = nextParked
            binding.cx5VehicleView.speedKmh = if (nextParked) 0f else 68f
            binding.tvSpeedValue.text = if (nextParked) "0" else "68"
            updateGearIndicator(nextParked)
        }

        binding.btnTurnLeft.setOnClickListener {
            binding.cx5VehicleView.turnLeftOn = !binding.cx5VehicleView.turnLeftOn
            if (binding.cx5VehicleView.turnLeftOn) binding.cx5VehicleView.turnRightOn = false
            updateTurnSignalButtons()
        }
        binding.btnTurnRight.setOnClickListener {
            binding.cx5VehicleView.turnRightOn = !binding.cx5VehicleView.turnRightOn
            if (binding.cx5VehicleView.turnRightOn) binding.cx5VehicleView.turnLeftOn = false
            updateTurnSignalButtons()
        }
        binding.btnHazard.setOnClickListener {
            binding.cx5VehicleView.hazardOn = !binding.cx5VehicleView.hazardOn
            updateTurnSignalButtons()
        }

        binding.btnDoorsToggle.setOnClickListener {
            if (!binding.cx5VehicleView.isParked) {
                binding.cx5VehicleView.isParked = true
                updateGearIndicator(true)
            }
            val nextOpen = !binding.cx5VehicleView.areAnyDoorsOpen()
            binding.cx5VehicleView.setAllDoorsOpen(nextOpen)
            binding.btnDoorsToggle.text = if (nextOpen) "🚗 關門" else "🚗 五門"
        }

        binding.btnMapRecenter.setOnClickListener { binding.btnActiveMap.performClick() }
        binding.btnMapZoomIn.setOnClickListener { binding.btnActiveMap.performClick() }
        binding.btnMapZoomOut.setOnClickListener { binding.btnActiveMap.performClick() }

        binding.btnActiveMap.setOnClickListener {
            launchPresetSmart(getActiveMapPreset())
        }
        binding.btnActiveMap.setOnLongClickListener { view ->
            showSwitcherPopup(view, mapPresets, getActiveMapPreset().id) { chosen ->
                prefs.edit().putString("active_map_id", chosen.id).apply()
                refreshMapAndMusicButtons()
                Toast.makeText(this, "已切換預設地圖為 ${chosen.label}", Toast.LENGTH_SHORT).show()
            }
            true
        }

        binding.btnActiveMusic.setOnClickListener {
            launchPresetSmart(getActiveMusicPreset())
        }
        binding.btnActiveMusic.setOnLongClickListener { view ->
            showSwitcherPopup(view, musicPresets, getActiveMusicPreset().id) { chosen ->
                prefs.edit().putString("active_music_id", chosen.id).apply()
                refreshMapAndMusicButtons()
                Toast.makeText(this, "已切換預設音樂為 ${chosen.label}", Toast.LENGTH_SHORT).show()
            }
            true
        }

        binding.btnMediaPrev.setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
        binding.btnMediaPlayPause.setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        binding.btnMediaNext.setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }

        binding.btnHeadlightToggle.setOnClickListener {
            val next = !binding.cx5VehicleView.headlightsOn
            binding.cx5VehicleView.headlightsOn = next
            binding.btnHeadlightToggle.text = if (next) "💡 大燈" else "💡 關"
        }
        binding.btnBrakeTest.setOnClickListener {
            val next = !binding.cx5VehicleView.brakeLightsOn
            binding.cx5VehicleView.brakeLightsOn = next
            binding.btnBrakeTest.setTextColor(
                ContextCompat.getColor(this, if (next) R.color.status_red else R.color.text_primary)
            )
        }
        binding.btnModeToggle.setOnClickListener {
            isDimMode = !isDimMode
            binding.rootContainer.alpha = if (isDimMode) 0.72f else 1.0f
            binding.btnModeToggle.text = if (isDimMode) "☀ 恢復" else "🌙 夜間"
        }

        binding.btnChristmasToggle.setOnClickListener {
            val next = !isChristmasMode
            prefs.edit().putBoolean("christmas_mode", next).apply()
            applyChristmasTheme(next)
            Toast.makeText(this, if (next) "已切換為聖誕節風格 🎄" else "已恢復經典深色風格", Toast.LENGTH_SHORT).show()
        }

        // Top-Left Home & Split/Wide-Nav Toggle (User-provided icons)
        binding.dockHome.alpha = 1.0f
        binding.dockSplitPage.alpha = 0.55f

        binding.dockHome.setOnClickListener {
            isSplitPageMode = false
            binding.leftPanel.visibility = View.VISIBLE
            binding.dockHome.alpha = 1.0f
            binding.dockSplitPage.alpha = 0.55f
            showAppDrawer(false)
        }
        binding.dockSplitPage.setOnClickListener {
            showAppDrawer(false)
            isSplitPageMode = !isSplitPageMode
            binding.leftPanel.visibility = if (isSplitPageMode) View.GONE else View.VISIBLE
            binding.dockSplitPage.alpha = if (isSplitPageMode) 1.0f else 0.55f
            binding.dockHome.alpha = if (isSplitPageMode) 0.55f else 1.0f
        }

        // Bottom-Left Single Icon Triggers for Brightness & Volume Popups
        binding.btnDockBrightness.setOnClickListener { showStepControlPopup(it, isBrightness = true) }
        binding.btnDockVolume.setOnClickListener { showStepControlPopup(it, isBrightness = false) }

        // Bottom Dock: 6 customizable app slots flush with map left edge
        setupCustomSlot(1, binding.slotCustom1)
        setupCustomSlot(2, binding.slotCustom2)
        setupCustomSlot(3, binding.slotCustom3)
        setupCustomSlot(4, binding.slotCustom4)
        setupCustomSlot(5, binding.slotCustom5)
        setupCustomSlot(6, binding.slotCustom6)

        // All Apps & Settings anchored bottom-right
        binding.dockApps.setOnClickListener {
            val isDrawerVisible = binding.appDrawerContainer.visibility == View.VISIBLE
            if (isDrawerVisible) showAppDrawer(false) else openAppDrawer(forSlotIndex = null)
        }
        binding.btnCloseDrawer.setOnClickListener { showAppDrawer(false) }
        binding.dockSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun requestWriteSettingsIfNeeded() {
        if (!Settings.System.canWrite(this)) {
            Toast.makeText(this, "請開啟「修改系統設定」以同步控制車機背光", Toast.LENGTH_LONG).show()
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun refreshBrightnessAndVolume() {
        brightnessPct = prefs.getInt("screen_brightness_pct", 80).coerceIn(10, 100)
        applyBrightness(brightnessPct)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        volumePct = (((curVol.toFloat() / maxVol) * 100f) / 5f).roundToInt() * 5
    }

    private fun adjustBrightness(deltaPct: Int) {
        brightnessPct = (brightnessPct + deltaPct).coerceIn(10, 100)
        prefs.edit().putInt("screen_brightness_pct", brightnessPct).apply()
        applyBrightness(brightnessPct)
    }

    private fun applyBrightness(pct: Int) {
        val lp = window.attributes
        lp.screenBrightness = (pct / 100f).coerceIn(0.05f, 1.0f)
        window.attributes = lp
        binding.rootContainer.alpha = (0.35f + (pct / 100f) * 0.65f).coerceIn(0.35f, 1.0f)

        if (Settings.System.canWrite(this)) {
            val sysVal = ((pct / 100f) * 255).roundToInt().coerceIn(12, 255)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, sysVal)
        }
    }

    private fun adjustVolumePct(deltaPct: Int) {
        volumePct = (volumePct + deltaPct).coerceIn(0, 100)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetVol = ((volumePct / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, AudioManager.FLAG_SHOW_UI)
    }

    private fun applyChristmasTheme(enabled: Boolean) {
        isChristmasMode = enabled
        binding.cx5VehicleView.christmasMode = enabled
        binding.topStatusBar.setBackgroundColor(Color.TRANSPARENT)
        binding.leftPanel.setBackgroundColor(Color.TRANSPARENT)
        binding.bottomDock.setBackgroundColor(Color.TRANSPARENT)
        updateGearIndicator(binding.cx5VehicleView.isParked)
        if (enabled) {
            binding.rootContainer.setBackgroundColor(Color.parseColor("#140C10"))
            binding.btnChristmasToggle.setBackgroundResource(R.drawable.bg_pill_blue)
            binding.tvGearIndicator.setTextColor(Color.parseColor("#FACC15"))
            binding.tvCanbusAc.text = "🎄 MAZDA CX-5"
            binding.tvCanbusAc.setTextColor(Color.parseColor("#FACC15"))
        } else {
            binding.rootContainer.setBackgroundColor(ContextCompat.getColor(this, R.color.bg_root))
            binding.btnChristmasToggle.setBackgroundResource(R.drawable.bg_pill_button)
            binding.tvGearIndicator.setTextColor(ContextCompat.getColor(this, R.color.tesla_blue))
            binding.tvCanbusAc.text = "MAZDA CX-5"
            binding.tvCanbusAc.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }

    private fun setupCustomSlot(slotIndex: Int, slotView: View) {
        slotView.setOnClickListener {
            val pkg = prefs.getString("custom_slot_${slotIndex}_pkg", null)
            if (pkg.isNullOrEmpty()) {
                openAppDrawer(forSlotIndex = slotIndex)
            } else {
                launchAppByPackages(listOf(pkg), "找不到該 App，請長按重新設定")
            }
        }
        slotView.setOnLongClickListener {
            openAppDrawer(forSlotIndex = slotIndex)
            true
        }
    }

    private fun refreshCustomShortcuts() {
        updateSlotUi(1, binding.imgSlot1, binding.txtSlot1)
        updateSlotUi(2, binding.imgSlot2, binding.txtSlot2)
        updateSlotUi(3, binding.imgSlot3, binding.txtSlot3)
        updateSlotUi(4, binding.imgSlot4, binding.txtSlot4)
        updateSlotUi(5, binding.imgSlot5, binding.txtSlot5)
        updateSlotUi(6, binding.imgSlot6, binding.txtSlot6)
    }

    private fun updateSlotUi(slotIndex: Int, iconView: ImageView, emptyPlusView: TextView) {
        val pkg = prefs.getString("custom_slot_${slotIndex}_pkg", null)
        val app = installedApps.find { it.packageName == pkg }
        if (app != null) {
            iconView.setImageDrawable(app.icon)
            iconView.visibility = View.VISIBLE
            emptyPlusView.visibility = View.GONE
        } else {
            iconView.visibility = View.GONE
            emptyPlusView.visibility = View.VISIBLE
            emptyPlusView.text = "+"
        }
    }

    private fun openAppDrawer(forSlotIndex: Int?) {
        pendingCustomSlotIndex = forSlotIndex
        binding.tvDrawerTitle.text = if (forSlotIndex != null) {
            "選擇要加入工作列第 $forSlotIndex 格的 App"
        } else {
            getString(R.string.apps_title)
        }
        showAppDrawer(true)
    }

    private fun showAppDrawer(show: Boolean) {
        binding.cardNav.visibility = if (show) View.GONE else View.VISIBLE
        binding.appDrawerContainer.visibility = if (show) View.VISIBLE else View.GONE
        if (!show) {
            pendingCustomSlotIndex = null
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }

    private fun launchPresetSmart(preset: AppPreset) {
        for (pkg in preset.packages) {
            val intent = packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            }
        }
        val match = installedApps.firstOrNull { app ->
            val lbl = app.label.lowercase(Locale.getDefault())
            val pkg = app.packageName.lowercase(Locale.getDefault())
            preset.keywords.any { kw -> lbl.contains(kw) || pkg.contains(kw) }
        }
        if (match != null) {
            val intent = packageManager.getLaunchIntentForPackage(match.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            }
        }
        Toast.makeText(this, "找不到「${preset.label}」，請確認是否已安裝或從全部應用開啟", Toast.LENGTH_SHORT).show()
    }

    private fun launchAppByPackages(packages: List<String>, fallbackToast: String) {
        for (pkg in packages) {
            val intent = packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            }
        }
        Toast.makeText(this, fallbackToast, Toast.LENGTH_SHORT).show()
    }

    private fun loadInstalledApps() {
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        installedApps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map {
                AppEntry(
                    label = it.loadLabel(packageManager).toString(),
                    packageName = it.activityInfo.packageName,
                    icon = it.loadIcon(packageManager)
                )
            }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }

        binding.rvApps.layoutManager = GridLayoutManager(this, 5)
        binding.rvApps.adapter = AppAdapter(installedApps) { app ->
            val slot = pendingCustomSlotIndex
            if (slot != null) {
                prefs.edit()
                    .putString("custom_slot_${slot}_pkg", app.packageName)
                    .putString("custom_slot_${slot}_label", app.label)
                    .apply()
                refreshCustomShortcuts()
                showAppDrawer(false)
                Toast.makeText(this, "已加入工作列第 $slot 格：${app.label}", Toast.LENGTH_SHORT).show()
            } else {
                val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            }
        }
    }

    private fun checkLocationPermission() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED) {
            startGpsUpdates()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun startGpsUpdates() {
        if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 600L, 1f, this)
        }
        if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 5f, this)
        }
    }

    override fun onLocationChanged(location: Location) {
        val speedKmhFloat = location.speed * 3.6f
        val speedKmh = speedKmhFloat.roundToInt()
        binding.tvSpeedValue.text = speedKmh.toString()
        binding.tvGpsStatus.text = getString(R.string.gps_locked)
        binding.tvGpsStatus.setTextColor(ContextCompat.getColor(this, R.color.status_green))

        val parkedNow = speedKmh < 1
        binding.cx5VehicleView.isParked = parkedNow
        updateGearIndicator(parkedNow)
        binding.cx5VehicleView.speedKmh = speedKmhFloat

        val isDecelerating = (lastSpeedKmh - speedKmhFloat) > 2.5f
        binding.cx5VehicleView.brakeLightsOn = isDecelerating || parkedNow
        lastSpeedKmh = speedKmhFloat
        binding.cx5VehicleView.invalidate()
    }

    private class AppAdapter(
        private val items: List<AppEntry>,
        private val onClick: (AppEntry) -> Unit
    ) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val icon: ImageView = view.findViewById(R.id.imgAppIcon)
            val label: TextView = view.findViewById(R.id.tvAppName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app_grid, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.icon.setImageDrawable(item.icon)
            holder.label.text = item.label
            holder.itemView.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = items.size
    }
}
