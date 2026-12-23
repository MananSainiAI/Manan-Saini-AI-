package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import android.os.SystemClock
import java.util.Locale

data class DeviceTelemetrySnapshot(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val powerSource: String,
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val ramPercent: Int,
    val storageFreeGb: Float,
    val storageTotalGb: Float,
    val networkLabel: String,
    val isOnline: Boolean,
    val uptimeLabel: String,
    val deviceModel: String,
    val androidVersion: String,
    val hasGyroscope: Boolean,
    val hasAccelerometer: Boolean,
    val hasMagnetometer: Boolean
) {
    fun toPromptContext(): String = buildString {
        appendLine("Live Device Telemetry:")
        appendLine("- Device: $deviceModel (Android $androidVersion)")
        appendLine("- Power: $batteryPercent% ($powerSource)")
        appendLine("- RAM: ${String.format(Locale.US, "%.1f / %.1f GB (%d%%)", ramUsedGb, ramTotalGb, ramPercent)}")
        appendLine("- Storage Free: ${String.format(Locale.US, "%.1f / %.1f GB", storageFreeGb, storageTotalGb)}")
        appendLine("- Network: $networkLabel")
        appendLine("- Uptime: $uptimeLabel")
    }

    fun toSpokenDiagnostics(): String {
        val powerState = if (isCharging) "charging on $powerSource" else "on battery"
        return "All systems online. Power core at $batteryPercent percent, $powerState. " +
            "Memory utilization is $ramPercent percent. " +
            "Storage has ${String.format(Locale.US, "%.1f", storageFreeGb)} gigabytes available. " +
            "Network uplink is $networkLabel."
    }
}

object DeviceTelemetryReader {
    fun read(context: Context): DeviceTelemetrySnapshot {
        val appContext = context.applicationContext

        // Battery (sticky broadcast, no permission needed)
        val batteryIntent = appContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val powerSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Power"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Power"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        // Memory
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val bytesPerGb = 1024f * 1024f * 1024f
        val totalRamGb = (memInfo.totalMem / bytesPerGb).coerceAtLeast(0.1f)
        val availRamGb = (memInfo.availMem / bytesPerGb).coerceAtLeast(0f)
        val usedRamGb = (totalRamGb - availRamGb).coerceAtLeast(0f)
        val ramPct = ((usedRamGb / totalRamGb) * 100f).toInt().coerceIn(0, 100)

        // Internal storage
        val (freeStorageGb, totalStorageGb) = try {
            val stat = StatFs(appContext.filesDir.absolutePath)
            val free = stat.availableBytes / bytesPerGb
            val total = (stat.totalBytes / bytesPerGb).coerceAtLeast(0.1f)
            free to total
        } catch (_: Exception) {
            0f to 1f
        }

        // Network capabilities
        val connectivity = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = connectivity?.activeNetwork
        val caps = activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
        val isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val networkLabel = when {
            caps == null || !isOnline -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }

        // Uptime
        val uptimeSec = (SystemClock.elapsedRealtime() / 1000L).coerceAtLeast(0L)
        val hours = uptimeSec / 3600L
        val mins = (uptimeSec % 3600L) / 60L
        val uptimeLabel = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"

        // Hardware sensors
        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasGyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
        val hasAccel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasMag = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null

        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase(Locale.US) }
        val model = Build.MODEL.orEmpty()
        val displayModel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"

        return DeviceTelemetrySnapshot(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            powerSource = powerSource,
            ramUsedGb = usedRamGb,
            ramTotalGb = totalRamGb,
            ramPercent = ramPct,
            storageFreeGb = freeStorageGb,
            storageTotalGb = totalStorageGb,
            networkLabel = networkLabel,
            isOnline = isOnline,
            uptimeLabel = uptimeLabel,
            deviceModel = displayModel.trim(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            hasGyroscope = hasGyro,
            hasAccelerometer = hasAccel,
            hasMagnetometer = hasMag
        )
    }
}
