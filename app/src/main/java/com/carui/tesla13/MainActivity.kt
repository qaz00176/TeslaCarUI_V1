package com.carui.tesla13

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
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
    val packages: List<String>
)

class MainActivity : AppCompatActivity(), LocationListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var locationManager: LocationManager
    private lateinit var audioManager: AudioManager
    private lateinit var prefs: SharedPreferences
    private lateinit var canbusReceiver: CanbusReceiver

    private var isDimMode = false
    private var brightnessPct = 80
    private var volumePct = 60
    private var isSplitPageMode = false
    private var lastSpeedKmh = 0f
    private var installedApps: List<AppEntry> = emptyList()
    private var pendingCustomSlotIndex: Int? = null

    private val mapPresets = listOf(
        AppPreset("google_maps", "Google 地圖", listOf("com.google.android.apps.maps")),
        AppPreset("naviking", "導航王", listOf("com.kingwaytek.naviking3d", "com.kingwaytek", "com.kingwaytek.naviking")),
        AppPreset("amap", "高德地圖", listOf("com.autonavi.minimap", "com.autonavi.amapauto"))
    )

    private val musicPresets = listOf(
        AppPreset("yt_music", "YT Music", listOf("com.google.android.apps.youtube.music")),
        AppPreset("spotify", "Spotify", listOf("com.spotify.music")),
        AppPreset("kkbox", "KKBOX", listOf("com.skysoft.kkbox.android"))
    )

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
        refreshMapAndMusicButtons()
        refreshCustomShortcuts()
        refreshBrightnessAndVolume()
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
            state.mrccActive?.let { binding.cx5VehicleView.mrccActive = it }
            state.mrccSetSpeed?.let { binding.cx5VehicleView.mrccSetSpeed = it }
            state.mrccGapLevel?.let { binding.cx5VehicleView.mrccGapLevel = it }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = CanbusReceiver.createFilter()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(canbusReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(canbusReceiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(canbusReceiver)
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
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
        val savedId = prefs.getString("active_map_id", "google_maps")
        return mapPresets.find { it.id == savedId } ?: mapPresets.first()
    }

    private fun getActiveMusicPreset(): AppPreset {
        val savedId = prefs.getString("active_music_id", "yt_music")
        return musicPresets.find { it.id == savedId } ?: musicPresets.first()
    }

    private fun refreshMapAndMusicButtons() {
        binding.btnActiveMap.text = "${getActiveMapPreset().label} ▼"
        binding.btnActiveMusic.text = "${getActiveMusicPreset().label} ▼"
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

    private fun setupButtons() {
        binding.tvGearIndicator.setOnClickListener {
            val nextParked = !binding.cx5VehicleView.isParked
            binding.cx5VehicleView.isParked = nextParked
            binding.cx5VehicleView.speedKmh = if (nextParked) 0f else 68f
            binding.tvSpeedValue.text = if (nextParked) "0" else "68"
            binding.tvGearIndicator.text = if (nextParked) "[P]  R  N  D" else "P  R  N  [D]"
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
                binding.tvGearIndicator.text = "[P]  R  N  D"
            }
            val nextOpen = !binding.cx5VehicleView.areAnyDoorsOpen()
            binding.cx5VehicleView.setAllDoorsOpen(nextOpen)
            binding.btnDoorsToggle.text = if (nextOpen) "五門全關" else "五門全開"
        }

        binding.btnActiveMap.setOnClickListener {
            val active = getActiveMapPreset()
            launchAppByPackages(active.packages, "尚未安裝 ${active.label}")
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
            val active = getActiveMusicPreset()
            launchAppByPackages(active.packages, "尚未安裝 ${active.label}")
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

        setupCustomSlot(1, binding.slotCustom1)
        setupCustomSlot(2, binding.slotCustom2)
        setupCustomSlot(3, binding.slotCustom3)

        binding.btnOpenApps.setOnClickListener { openAppDrawer(forSlotIndex = null) }
        binding.btnCloseDrawer.setOnClickListener { showAppDrawer(false) }

        binding.btnHeadlightToggle.setOnClickListener {
            val next = !binding.cx5VehicleView.headlightsOn
            binding.cx5VehicleView.headlightsOn = next
            binding.btnHeadlightToggle.text = if (next) "大燈 ☀" else "大燈 ✕"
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
            binding.btnModeToggle.text = if (isDimMode) "恢復亮度" else "極簡夜間"
        }

        // Brightness & Volume Controls
        binding.btnBrightDown.setOnClickListener { adjustBrightness(-10) }
        binding.btnBrightUp.setOnClickListener { adjustBrightness(10) }
        binding.btnVolDown.setOnClickListener { adjustVolumePct(-5) }
        binding.btnVolUp.setOnClickListener { adjustVolumePct(5) }
        binding.btnMrccToggle.setOnClickListener {
            if (binding.cx5VehicleView.isParked) {
                binding.cx5VehicleView.isParked = false
                binding.cx5VehicleView.speedKmh = 95f
                binding.tvSpeedValue.text = "95"
                binding.tvGearIndicator.text = "P  R  N  [D]"
            }
            val next = !binding.cx5VehicleView.mrccActive
            binding.cx5VehicleView.mrccActive = next
            binding.btnMrccToggle.setBackgroundResource(
                if (next) R.drawable.bg_pill_blue else R.drawable.bg_pill_button
            )
        }

        // Bottom Dock (Home + Split-Page switcher right next to Home)
        binding.dockHome.setOnClickListener {
            isSplitPageMode = false
            binding.bottomCardsRow.visibility = View.VISIBLE
            binding.dockSplitPage.setBackgroundResource(R.drawable.bg_pill_button)
            showAppDrawer(false)
        }
        binding.dockSplitPage.setOnClickListener {
            showAppDrawer(false)
            isSplitPageMode = !isSplitPageMode
            binding.bottomCardsRow.visibility = if (isSplitPageMode) View.GONE else View.VISIBLE
            binding.dockSplitPage.setBackgroundResource(
                if (isSplitPageMode) R.drawable.bg_pill_blue else R.drawable.bg_pill_button
            )
            Toast.makeText(
                this,
                if (isSplitPageMode) "已切換為寬版導航分頁" else "已恢復雙欄主控台",
                Toast.LENGTH_SHORT
            ).show()
        }
        binding.dockNav.setOnClickListener { binding.btnActiveMap.performClick() }
        binding.dockMusic.setOnClickListener { binding.btnActiveMusic.performClick() }
        binding.dockApps.setOnClickListener {
            val isDrawerVisible = binding.appDrawerContainer.visibility == View.VISIBLE
            if (isDrawerVisible) showAppDrawer(false) else openAppDrawer(forSlotIndex = null)
        }
        binding.dockSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun refreshBrightnessAndVolume() {
        brightnessPct = prefs.getInt("screen_brightness_pct", 80).coerceIn(10, 100)
        applyBrightness(brightnessPct)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        volumePct = (((curVol.toFloat() / maxVol) * 100f) / 5f).roundToInt() * 5
        updateVolumeDisplay()
    }

    private fun adjustBrightness(deltaPct: Int) {
        brightnessPct = (brightnessPct + deltaPct).coerceIn(10, 100)
        prefs.edit().putInt("screen_brightness_pct", brightnessPct).apply()
        applyBrightness(brightnessPct)
    }

    private fun applyBrightness(pct: Int) {
        binding.tvBrightnessVal.text = "☀ $pct%"
        val lp = window.attributes
        lp.screenBrightness = (pct / 100f).coerceIn(0.05f, 1.0f)
        window.attributes = lp

        if (Settings.System.canWrite(this)) {
            val sysVal = ((pct / 100f) * 255).roundToInt().coerceIn(12, 255)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, sysVal)
        }
    }

    private fun adjustVolumePct(deltaPct: Int) {
        volumePct = (volumePct + deltaPct).coerceIn(0, 100)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetVol = ((volumePct / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
        updateVolumeDisplay()
    }

    private fun updateVolumeDisplay() {
        binding.tvVolumeVal.text = if (volumePct == 0) "🔇 0%" else "🔊 $volumePct%"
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
        updateSlotUi(1, binding.imgCustom1, binding.tvCustom1)
        updateSlotUi(2, binding.imgCustom2, binding.tvCustom2)
        updateSlotUi(3, binding.imgCustom3, binding.tvCustom3)
    }

    private fun updateSlotUi(slotIndex: Int, iconView: ImageView, labelView: TextView) {
        val pkg = prefs.getString("custom_slot_${slotIndex}_pkg", null)
        val savedLabel = prefs.getString("custom_slot_${slotIndex}_label", null)
        val app = installedApps.find { it.packageName == pkg }
        if (app != null) {
            iconView.setImageDrawable(app.icon)
            iconView.visibility = View.VISIBLE
            labelView.text = app.label
        } else if (!savedLabel.isNullOrEmpty()) {
            iconView.visibility = View.GONE
            labelView.text = savedLabel
        } else {
            iconView.visibility = View.GONE
            labelView.text = "+ 自訂 App $slotIndex"
        }
    }

    private fun openAppDrawer(forSlotIndex: Int?) {
        pendingCustomSlotIndex = forSlotIndex
        binding.tvDrawerTitle.text = if (forSlotIndex != null) {
            "選擇要綁定到「自訂捷徑 $forSlotIndex」的 App"
        } else {
            getString(R.string.apps_title)
        }
        showAppDrawer(true)
    }

    private fun showAppDrawer(show: Boolean) {
        binding.dashboardContainer.visibility = if (show) View.GONE else View.VISIBLE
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
                Toast.makeText(this, "已設定捷徑 $slot：${app.label}", Toast.LENGTH_SHORT).show()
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
        binding.tvAltitudeCoords.text = String.format(
            Locale.US,
            "%.4f, %.4f  •  海拔 %.0f m",
            location.latitude,
            location.longitude,
            location.altitude
        )

        val parkedNow = speedKmh < 1
        binding.cx5VehicleView.isParked = parkedNow
        binding.tvGearIndicator.text = if (parkedNow) "[P]  R  N  D" else "P  R  N  [D]"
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
