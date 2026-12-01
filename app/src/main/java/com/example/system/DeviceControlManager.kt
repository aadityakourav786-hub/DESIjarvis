package com.example.system

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "DeviceControlManager"

data class DeviceTelemetry(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val chargingSource: String = "Battery",
    val batteryTempC: Float = 0f,
    val isOnline: Boolean = false,
    val networkType: String = "Checking…",
    val flashlightAvailable: Boolean = false,
    val flashlightOn: Boolean = false,
    val mediaVolumePercent: Int = 50,
    val ringVolumePercent: Int = 50,
    val deviceModel: String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

class DeviceControlManager(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager =
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private var torchCameraId: String? = null

    private val _telemetry = MutableStateFlow(DeviceTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            intent?.let { updateBatteryFromIntent(it) }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNetworkState()
        }

        override fun onLost(network: Network) {
            refreshNetworkState()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            refreshNetworkState()
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _telemetry.value = _telemetry.value.copy(flashlightOn = enabled)
            }
        }
    }

    private var receiversRegistered = false

    init {
        resolveTorchCamera()
        refreshAllTelemetry()
    }

    fun startMonitoring() {
        if (receiversRegistered) return
        try {
            val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val sticky = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(batteryReceiver, batteryFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(batteryReceiver, batteryFilter)
            }
            sticky?.let { updateBatteryFromIntent(it) }

            connectivityManager.registerDefaultNetworkCallback(networkCallback)
            cameraManager.registerTorchCallback(torchCallback, null)
            receiversRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "Error registering device monitors", e)
        }
        refreshAllTelemetry()
    }

    fun stopMonitoring() {
        if (!receiversRegistered) return
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        try {
            cameraManager.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
        receiversRegistered = false
    }

    fun refreshAllTelemetry() {
        refreshBatteryState()
        refreshNetworkState()
        refreshVolumes()
    }

    private fun resolveTorchCamera() {
        val hasFlash = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        if (!hasFlash) {
            _telemetry.value = _telemetry.value.copy(flashlightAvailable = false)
            return
        }
        try {
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (flashAvailable && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    torchCameraId = id
                    _telemetry.value = _telemetry.value.copy(flashlightAvailable = true)
                    return
                }
            }
            // Fallback to any camera with flash
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                    torchCameraId = id
                    _telemetry.value = _telemetry.value.copy(flashlightAvailable = true)
                    return
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Torch lookup failed", e)
        }
    }

    private fun refreshBatteryState() {
        try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                updateBatteryFromIntent(intent)
            } else {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                _telemetry.value = _telemetry.value.copy(
                    batteryPercent = level.coerceIn(0, 100),
                    isCharging = bm.isCharging
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Battery refresh failed", e)
        }
    }

    private fun updateBatteryFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (isCharging) "Charging" else "Discharging"
        }
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        _telemetry.value = _telemetry.value.copy(
            batteryPercent = percent,
            isCharging = isCharging,
            chargingSource = source,
            batteryTempC = tempTenths / 10f
        )
    }

    fun refreshNetworkState() {
        try {
            val activeNetwork = connectivityManager.activeNetwork
            val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
            val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val hasBasicInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val online = hasInternet || hasBasicInternet

            val type = when {
                !online -> "Offline"
                caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Connected"
            }
            _telemetry.value = _telemetry.value.copy(isOnline = online, networkType = type)
        } catch (e: Exception) {
            Log.e(TAG, "Network check failed", e)
            _telemetry.value = _telemetry.value.copy(isOnline = false, networkType = "Offline")
        }
    }

    fun refreshVolumes() {
        try {
            val mediaMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val mediaCurr = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val ringMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1)
            val ringCurr = audioManager.getStreamVolume(AudioManager.STREAM_RING)
            _telemetry.value = _telemetry.value.copy(
                mediaVolumePercent = (mediaCurr * 100) / mediaMax,
                ringVolumePercent = (ringCurr * 100) / ringMax
            )
        } catch (e: Exception) {
            Log.e(TAG, "Volume read failed", e)
        }
    }

    fun setFlashlight(enable: Boolean): Result<Boolean> {
        val id = torchCameraId
        if (id == null || !_telemetry.value.flashlightAvailable) {
            return Result.failure(IllegalStateException("Flashlight hardware is not available on this device."))
        }
        return try {
            cameraManager.setTorchMode(id, enable)
            _telemetry.value = _telemetry.value.copy(flashlightOn = enable)
            Result.success(enable)
        } catch (e: Exception) {
            Log.e(TAG, "setTorchMode failed", e)
            Result.failure(e)
        }
    }

    fun setMediaVolumePercent(percent: Int): Int {
        val clamped = percent.coerceIn(0, 100)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        refreshVolumes()
        return _telemetry.value.mediaVolumePercent
    }

    fun adjustMediaVolume(direction: Int): Int {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
        refreshVolumes()
        return _telemetry.value.mediaVolumePercent
    }

    fun getLaunchableApps(): List<InstalledAppInfo> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolveInfos
                .filter { it.activityInfo.packageName != context.packageName }
                .map {
                    InstalledAppInfo(
                        label = it.loadLabel(pm).toString(),
                        packageName = it.activityInfo.packageName
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying launchable apps", e)
            emptyList()
        }
    }

    fun findMatchingApp(queryName: String): InstalledAppInfo? {
        val q = queryName.trim().lowercase()
        if (q.isBlank()) return null

        val aliasPackageHints = mapOf(
            "youtube" to listOf("youtube"),
            "whatsapp" to listOf("whatsapp"),
            "chrome" to listOf("chrome"),
            "google" to listOf("googlequicksearchbox", "chrome"),
            "maps" to listOf("maps"),
            "camera" to listOf("camera"),
            "settings" to listOf("settings"),
            "calculator" to listOf("calculator"),
            "clock" to listOf("deskclock", "clock"),
            "calendar" to listOf("calendar"),
            "gmail" to listOf("gm", "gmail"),
            "play store" to listOf("vending"),
            "spotify" to listOf("spotify"),
            "instagram" to listOf("instagram"),
            "phone" to listOf("dialer"),
            "messages" to listOf("messaging", "messages")
        )

        val apps = getLaunchableApps()
        // 1. Exact label match
        apps.firstOrNull { it.label.lowercase() == q }?.let { return it }
        // 2. Label contains query
        apps.firstOrNull { it.label.lowercase().contains(q) || q.contains(it.label.lowercase()) }
            ?.let { return it }
        // 3. Alias package hint match
        for ((alias, hints) in aliasPackageHints) {
            if (q.contains(alias)) {
                apps.firstOrNull { app ->
                    hints.any { hint -> app.packageName.lowercase().contains(hint) }
                }?.let { return it }
            }
        }
        return null
    }

    fun launchApp(packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed launching $packageName", e)
            false
        }
    }

    fun openUrl(url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed opening URL $url", e)
            false
        }
    }

    fun openSoundSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed opening sound settings", e)
            false
        }
    }

    fun googleSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return "https://www.google.com/search?q=$encoded"
    }

    fun youtubeSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return "https://www.youtube.com/results?search_query=$encoded"
    }

    fun formattedDateTime(): Pair<String, String> {
        val now = Date()
        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(now)
        return timeStr to dateStr
    }

    fun hasCoarseLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("MissingPermission")
    fun getCoarseLocationOrNull(): Location? {
        if (!hasCoarseLocationPermission()) return null
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read coarse location", e)
            null
        }
    }
}
