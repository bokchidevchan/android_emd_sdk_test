package io.github.bokchidevchan.edm.sdk

import android.content.Context
import android.os.ParcelFileDescriptor
import io.github.bokchidevchan.edm.sdk.connection.ConnectionManager
import io.github.bokchidevchan.edm.sdk.connection.ConnectionState
import io.github.bokchidevchan.edm.sdk.flow.MetricsFlow
import io.github.bokchidevchan.edm.shared.IEDMCallback
import io.github.bokchidevchan.edm.shared.model.CommandRequest
import io.github.bokchidevchan.edm.shared.model.CommandResult
import io.github.bokchidevchan.edm.shared.model.CommandStatus
import io.github.bokchidevchan.edm.shared.model.ErrorCodes
import io.github.bokchidevchan.edm.shared.model.SystemMetrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import timber.log.Timber
import java.io.File

/**
 * Main entry point for the EDM SDK.
 * Provides access to device management functionality through the EDM Agent service.
 */
class EDMClient private constructor(
    private val context: Context
) {
    private val connectionManager = ConnectionManager(context)
    private val metricsFlow = MetricsFlow(connectionManager)

    /**
     * Current connection state.
     */
    val connectionState: StateFlow<ConnectionState>
        get() = connectionManager.connectionState

    /**
     * Whether the client is currently connected to the EDM service.
     */
    val isConnected: Boolean
        get() = connectionManager.isConnected

    /**
     * Flow of system metrics updates.
     */
    val metricsUpdates: Flow<SystemMetrics>
        get() = metricsFlow.metricsFlow

    /**
     * Flow of command results.
     */
    val commandResults: Flow<CommandResult>
        get() = metricsFlow.commandResultsFlow

    /**
     * Connect to the EDM Agent service.
     */
    fun connect(): Boolean {
        return connectionManager.connect()
    }

    /**
     * Disconnect from the EDM Agent service.
     */
    fun disconnect() {
        connectionManager.disconnect()
    }

    /**
     * Register a callback for EDM events.
     */
    fun registerCallback(callback: IEDMCallback) {
        connectionManager.registerCallback(callback)
    }

    /**
     * Unregister a previously registered callback.
     */
    fun unregisterCallback(callback: IEDMCallback) {
        connectionManager.unregisterCallback(callback)
    }

    // ============== Commands ==============

    /**
     * Execute a command synchronously.
     * @return CommandResult or null if not connected
     */
    fun executeCommand(request: CommandRequest): CommandResult? {
        return connectionManager.withService { service ->
            service.executeCommand(request)
        }
    }

    /**
     * Execute a command asynchronously.
     * Result will be delivered via the commandResults flow.
     * @return Command ID for tracking, or null if not connected
     */
    fun executeCommandAsync(request: CommandRequest): String? {
        return connectionManager.withService { service ->
            service.executeCommandAsync(request)
        }
    }

    // ============== Metrics ==============

    /**
     * Get current system metrics.
     */
    fun getSystemMetrics(): SystemMetrics? {
        return connectionManager.withService { service ->
            service.systemMetrics
        }
    }

    // ============== Device Owner Status ==============

    /**
     * Check if the agent is running as Device Owner.
     */
    fun isDeviceOwner(): Boolean {
        return connectionManager.withService { service ->
            service.isDeviceOwner
        } ?: false
    }

    // ============== Kiosk Mode ==============

    /**
     * Enable kiosk mode for a package.
     */
    fun enableKioskMode(packageName: String): Boolean {
        return connectionManager.withService { service ->
            service.enableKioskMode(packageName)
        } ?: false
    }

    /**
     * Disable kiosk mode.
     */
    fun disableKioskMode(): Boolean {
        return connectionManager.withService { service ->
            service.disableKioskMode()
        } ?: false
    }

    /**
     * Check if kiosk mode is enabled.
     */
    fun isKioskModeEnabled(): Boolean {
        return connectionManager.withService { service ->
            service.isKioskModeEnabled
        } ?: false
    }

    // ============== App Management ==============

    /**
     * Install an APK from a file.
     */
    fun installPackage(apkFile: File, packageName: String): Boolean {
        if (!apkFile.exists()) {
            Timber.e("APK file does not exist: ${apkFile.absolutePath}")
            return false
        }

        return try {
            val pfd = ParcelFileDescriptor.open(apkFile, ParcelFileDescriptor.MODE_READ_ONLY)
            connectionManager.withService { service ->
                service.installPackage(pfd, packageName)
            } ?: false
        } catch (e: Exception) {
            Timber.e(e, "Failed to install package")
            false
        }
    }

    /**
     * Uninstall a package.
     */
    fun uninstallPackage(packageName: String): Boolean {
        return connectionManager.withService { service ->
            service.uninstallPackage(packageName)
        } ?: false
    }

    /**
     * Get list of managed packages.
     */
    fun getManagedPackages(): String? {
        return connectionManager.withService { service ->
            service.managedPackages
        }
    }

    // ============== Security Policy ==============

    /**
     * Set security policy from JSON.
     */
    fun setSecurityPolicy(policyJson: String): Boolean {
        return connectionManager.withService { service ->
            service.setSecurityPolicy(policyJson)
        } ?: false
    }

    /**
     * Get current security policy as JSON.
     */
    fun getSecurityPolicy(): String? {
        return connectionManager.withService { service ->
            service.securityPolicy
        }
    }

    // ============== Device Control ==============

    /**
     * Lock the device.
     */
    fun lockDevice(): Boolean {
        return connectionManager.withService { service ->
            service.lockDevice()
        } ?: false
    }

    /**
     * Wipe the device (factory reset).
     * WARNING: This is destructive!
     */
    fun wipeDevice(flags: Int = 0): Boolean {
        return connectionManager.withService { service ->
            service.wipeDevice(flags)
        } ?: false
    }

    // ============== Network ==============

    /**
     * Set WiFi configuration.
     */
    fun setWifiConfiguration(ssid: String, password: String, hidden: Boolean = false): Boolean {
        return connectionManager.withService { service ->
            service.setWifiConfiguration(ssid, password, hidden)
        } ?: false
    }

    /**
     * Enable or disable WiFi.
     */
    fun setWifiEnabled(enabled: Boolean): Boolean {
        return connectionManager.withService { service ->
            service.setWifiEnabled(enabled)
        } ?: false
    }

    // ============== Service Info ==============

    /**
     * Get service version.
     */
    fun getServiceVersion(): String? {
        return connectionManager.withService { service ->
            service.serviceVersion
        }
    }

    /**
     * Get device ID.
     */
    fun getDeviceId(): String? {
        return connectionManager.withService { service ->
            service.deviceId
        }
    }

    // ============== Convenience Methods ==============

    /**
     * Ping the service.
     */
    fun ping(): CommandResult? {
        return executeCommand(CommandRequest.ping())
    }

    /**
     * Check if service is available and responsive.
     */
    fun isServiceAvailable(): Boolean {
        if (!isConnected) return false
        val result = ping()
        return result?.status == CommandStatus.SUCCESS
    }

    companion object {
        @Volatile
        private var instance: EDMClient? = null

        /**
         * Get or create the EDM Client instance.
         */
        fun getInstance(context: Context): EDMClient {
            return instance ?: synchronized(this) {
                instance ?: EDMClient(context.applicationContext).also {
                    instance = it
                }
            }
        }

        /**
         * Create a new EDM Client instance.
         * Use getInstance() for singleton access.
         */
        fun create(context: Context): EDMClient {
            return EDMClient(context.applicationContext)
        }
    }
}
