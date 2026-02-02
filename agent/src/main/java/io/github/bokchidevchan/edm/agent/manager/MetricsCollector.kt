package io.github.bokchidevchan.edm.agent.manager

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.bokchidevchan.edm.shared.model.SystemMetrics
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Collector for system metrics.
 */
@Singleton
class MetricsCollector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager

    /**
     * Collect current system metrics.
     */
    fun collectMetrics(): SystemMetrics {
        return SystemMetrics(
            cpuUsage = getCpuUsage(),
            totalRam = getTotalRam(),
            availableRam = getAvailableRam(),
            totalStorage = getTotalStorage(),
            availableStorage = getAvailableStorage(),
            batteryLevel = getBatteryLevel(),
            isCharging = isCharging(),
            batteryTemperature = getBatteryTemperature(),
            networkType = getNetworkType(),
            signalStrength = getSignalStrength(),
            wifiEnabled = wifiManager.isWifiEnabled,
            wifiSsid = getConnectedWifiSsid(),
            isScreenOn = powerManager.isInteractive,
            timestamp = System.currentTimeMillis()
        )
    }

    /**
     * Flow that emits metrics on battery changes.
     */
    fun batteryMetricsFlow(): Flow<SystemMetrics> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(collectMetrics())
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }

        context.registerReceiver(receiver, filter)

        awaitClose {
            context.unregisterReceiver(receiver)
        }
    }

    private fun getCpuUsage(): Float {
        // Simplified CPU usage - reading /proc/stat would be more accurate
        return try {
            val runtime = Runtime.getRuntime()
            val usedMemory = (runtime.totalMemory() - runtime.freeMemory()).toFloat()
            val maxMemory = runtime.maxMemory().toFloat()
            (usedMemory / maxMemory) * 100
        } catch (e: Exception) {
            Timber.w(e, "Failed to get CPU usage")
            0f
        }
    }

    private fun getTotalRam(): Long {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return memInfo.totalMem
    }

    private fun getAvailableRam(): Long {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return memInfo.availMem
    }

    private fun getTotalStorage(): Long {
        return try {
            val statFs = StatFs(Environment.getDataDirectory().path)
            statFs.blockCountLong * statFs.blockSizeLong
        } catch (e: Exception) {
            Timber.w(e, "Failed to get total storage")
            0L
        }
    }

    private fun getAvailableStorage(): Long {
        return try {
            val statFs = StatFs(Environment.getDataDirectory().path)
            statFs.availableBlocksLong * statFs.blockSizeLong
        } catch (e: Exception) {
            Timber.w(e, "Failed to get available storage")
            0L
        }
    }

    private fun getBatteryLevel(): Int {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun isCharging(): Boolean {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return batteryManager.isCharging
    }

    private fun getBatteryTemperature(): Float {
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus = context.registerReceiver(null, intentFilter)
        val temperature = batteryStatus?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return temperature / 10.0f
    }

    private fun getNetworkType(): String {
        val network = connectivityManager.activeNetwork ?: return "NONE"
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return "NONE"

        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "MOBILE"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            else -> "OTHER"
        }
    }

    private fun getSignalStrength(): Int {
        val network = connectivityManager.activeNetwork ?: return 0
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return 0

        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                val rssi = wifiManager.connectionInfo.rssi
                WifiManager.calculateSignalLevel(rssi, 5)
            }
            else -> 0
        }
    }

    private fun getConnectedWifiSsid(): String? {
        if (!wifiManager.isWifiEnabled) return null

        return try {
            val connectionInfo = wifiManager.connectionInfo
            val ssid = connectionInfo.ssid
            if (ssid == "<unknown ssid>") null else ssid?.removeSurrounding("\"")
        } catch (e: Exception) {
            Timber.w(e, "Failed to get WiFi SSID")
            null
        }
    }
}
