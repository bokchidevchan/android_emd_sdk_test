package io.github.bokchidevchan.edm.agent

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint
import io.github.bokchidevchan.edm.agent.manager.DevicePolicyController
import io.github.bokchidevchan.edm.agent.manager.MetricsCollector
import io.github.bokchidevchan.edm.agent.service.EDMService
import javax.inject.Inject

@AndroidEntryPoint
class AgentActivity : ComponentActivity() {

    @Inject
    lateinit var devicePolicyController: DevicePolicyController

    @Inject
    lateinit var metricsCollector: MetricsCollector

    private lateinit var statusTextView: TextView
    private lateinit var metricsTextView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Create UI programmatically
        val scrollView = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        // Title
        val titleText = TextView(this).apply {
            text = "EDM Agent"
            textSize = 24f
            setPadding(0, 0, 0, 32)
        }
        layout.addView(titleText)

        // Status
        statusTextView = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 16)
        }
        layout.addView(statusTextView)

        // Start Service Button
        val startServiceButton = Button(this).apply {
            text = "Start Service"
            setOnClickListener { startEDMService() }
        }
        layout.addView(startServiceButton)

        // Stop Service Button
        val stopServiceButton = Button(this).apply {
            text = "Stop Service"
            setOnClickListener { stopEDMService() }
        }
        layout.addView(stopServiceButton)

        // Refresh Metrics Button
        val refreshButton = Button(this).apply {
            text = "Refresh Metrics"
            setOnClickListener { refreshMetrics() }
        }
        layout.addView(refreshButton)

        // Metrics display
        metricsTextView = TextView(this).apply {
            textSize = 12f
            setPadding(0, 16, 0, 0)
        }
        layout.addView(metricsTextView)

        scrollView.addView(layout)
        setContentView(scrollView)

        updateStatus()
        refreshMetrics()
    }

    private fun startEDMService() {
        val intent = Intent(this, EDMService::class.java).apply {
            action = EDMService.ACTION_START_SERVICE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        updateStatus()
    }

    private fun stopEDMService() {
        val intent = Intent(this, EDMService::class.java).apply {
            action = EDMService.ACTION_STOP_SERVICE
        }
        startService(intent)
        updateStatus()
    }

    private fun updateStatus() {
        val isDeviceOwner = devicePolicyController.isDeviceOwner
        val isDeviceAdmin = devicePolicyController.isDeviceAdmin

        statusTextView.text = buildString {
            appendLine("Device Owner: $isDeviceOwner")
            appendLine("Device Admin: $isDeviceAdmin")
            appendLine("Package: ${packageName}")
            appendLine("Version: ${packageManager.getPackageInfo(packageName, 0).versionName}")
        }
    }

    private fun refreshMetrics() {
        val metrics = metricsCollector.collectMetrics()

        metricsTextView.text = buildString {
            appendLine("=== System Metrics ===")
            appendLine()
            appendLine("CPU Usage: ${String.format("%.1f", metrics.cpuUsage)}%")
            appendLine("RAM: ${formatBytes(metrics.availableRam)} / ${formatBytes(metrics.totalRam)} (${String.format("%.1f", metrics.ramUsagePercent)}% used)")
            appendLine("Storage: ${formatBytes(metrics.availableStorage)} / ${formatBytes(metrics.totalStorage)} (${String.format("%.1f", metrics.storageUsagePercent)}% used)")
            appendLine()
            appendLine("Battery: ${metrics.batteryLevel}%")
            appendLine("Charging: ${metrics.isCharging}")
            appendLine("Temperature: ${String.format("%.1f", metrics.batteryTemperature)}°C")
            appendLine()
            appendLine("Network: ${metrics.networkType}")
            appendLine("WiFi Enabled: ${metrics.wifiEnabled}")
            appendLine("WiFi SSID: ${metrics.wifiSsid ?: "N/A"}")
            appendLine("Signal: ${metrics.signalStrength}/4")
            appendLine()
            appendLine("Screen On: ${metrics.isScreenOn}")
            appendLine()
            appendLine("Timestamp: ${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(metrics.timestamp))}")
        }
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1_000_000_000 -> "${String.format("%.1f", bytes / 1_000_000_000.0)} GB"
            bytes >= 1_000_000 -> "${String.format("%.1f", bytes / 1_000_000.0)} MB"
            bytes >= 1_000 -> "${String.format("%.1f", bytes / 1_000.0)} KB"
            else -> "$bytes B"
        }
    }
}
