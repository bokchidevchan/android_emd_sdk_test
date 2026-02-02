package io.github.bokchidevchan.android_emd_sdk_test

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.bokchidevchan.android_emd_sdk_test.ui.theme.AndroidEMDSDKTestTheme
import io.github.bokchidevchan.edm.sdk.EDMClient
import io.github.bokchidevchan.edm.sdk.connection.ConnectionState
import io.github.bokchidevchan.edm.shared.model.CommandRequest
import io.github.bokchidevchan.edm.shared.model.SystemMetrics
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AndroidEMDSDKTestTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    EDMDemoScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun EDMDemoScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val edmClient = remember { EDMClient.getInstance(context) }

    var connectionState by remember { mutableStateOf<ConnectionState>(ConnectionState.Disconnected) }
    var metrics by remember { mutableStateOf<SystemMetrics?>(null) }
    var isDeviceOwner by remember { mutableStateOf(false) }
    var serviceVersion by remember { mutableStateOf<String?>(null) }
    var deviceId by remember { mutableStateOf<String?>(null) }
    var lastPingResult by remember { mutableStateOf<String?>(null) }

    // Collect connection state
    LaunchedEffect(edmClient) {
        edmClient.connectionState.collectLatest { state ->
            connectionState = state
            if (state is ConnectionState.Connected) {
                isDeviceOwner = edmClient.isDeviceOwner()
                serviceVersion = edmClient.getServiceVersion()
                deviceId = edmClient.getDeviceId()
                metrics = edmClient.getSystemMetrics()
            }
        }
    }

    // Collect metrics updates
    LaunchedEffect(edmClient) {
        edmClient.metricsUpdates.collectLatest { m ->
            metrics = m
        }
    }

    // Cleanup
    DisposableEffect(edmClient) {
        onDispose {
            edmClient.disconnect()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "EDM SDK Demo",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Connection Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = when (connectionState) {
                    is ConnectionState.Connected -> MaterialTheme.colorScheme.primaryContainer
                    is ConnectionState.Failed -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Connection Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "State: ${connectionState.toDisplayString()}")
                serviceVersion?.let { Text(text = "Service Version: $it") }
                deviceId?.let { Text(text = "Device ID: $it") }
                Text(text = "Device Owner: $isDeviceOwner")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Connection Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { edmClient.connect() },
                enabled = connectionState !is ConnectionState.Connected,
                modifier = Modifier.weight(1f)
            ) {
                Text("Connect")
            }

            Button(
                onClick = { edmClient.disconnect() },
                enabled = connectionState is ConnectionState.Connected,
                modifier = Modifier.weight(1f)
            ) {
                Text("Disconnect")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // System Metrics Card
        metrics?.let { m ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "System Metrics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    MetricRow("Battery", "${m.batteryLevel}%${if (m.isCharging) " (Charging)" else ""}")
                    MetricRow("RAM Usage", "${String.format("%.1f", m.ramUsagePercent)}%")
                    MetricRow("Storage Usage", "${String.format("%.1f", m.storageUsagePercent)}%")
                    MetricRow("Network", m.networkType)
                    m.wifiSsid?.let { MetricRow("WiFi", it) }
                    MetricRow("Screen", if (m.isScreenOn) "On" else "Off")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Actions
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Actions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        val result = edmClient.ping()
                        lastPingResult = result?.let {
                            "Status: ${it.status}, Duration: ${it.durationMs}ms"
                        } ?: "Failed"
                    },
                    enabled = connectionState is ConnectionState.Connected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ping Service")
                }

                lastPingResult?.let {
                    Text(text = "Last Ping: $it", style = MaterialTheme.typography.bodySmall)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { metrics = edmClient.getSystemMetrics() },
                    enabled = connectionState is ConnectionState.Connected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Refresh Metrics")
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { edmClient.lockDevice() },
                    enabled = connectionState is ConnectionState.Connected && isDeviceOwner,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lock Device")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Kiosk Mode (Device Owner only)
        if (isDeviceOwner) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Kiosk Mode (Device Owner)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    var kioskEnabled by remember { mutableStateOf(false) }

                    LaunchedEffect(connectionState) {
                        if (connectionState is ConnectionState.Connected) {
                            kioskEnabled = edmClient.isKioskModeEnabled()
                        }
                    }

                    Text(text = "Kiosk Mode: ${if (kioskEnabled) "Enabled" else "Disabled"}")

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                edmClient.enableKioskMode(context.packageName)
                                kioskEnabled = edmClient.isKioskModeEnabled()
                            },
                            enabled = !kioskEnabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Enable")
                        }

                        Button(
                            onClick = {
                                edmClient.disableKioskMode()
                                kioskEnabled = edmClient.isKioskModeEnabled()
                            },
                            enabled = kioskEnabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Disable")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

fun ConnectionState.toDisplayString(): String = when (this) {
    is ConnectionState.Disconnected -> "Disconnected"
    is ConnectionState.Connecting -> "Connecting..."
    is ConnectionState.Connected -> "Connected"
    is ConnectionState.Failed -> "Failed: ${reason.name}"
    is ConnectionState.Reconnecting -> "Reconnecting..."
}
