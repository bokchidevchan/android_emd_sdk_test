package io.github.bokchidevchan.edm.agent.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.RemoteCallbackList
import android.os.RemoteException
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.bokchidevchan.edm.agent.AgentActivity
import io.github.bokchidevchan.edm.agent.EDMAgentApplication
import io.github.bokchidevchan.edm.agent.R
import io.github.bokchidevchan.edm.agent.manager.AppInstallManager
import io.github.bokchidevchan.edm.agent.manager.DevicePolicyController
import io.github.bokchidevchan.edm.agent.manager.MetricsCollector
import io.github.bokchidevchan.edm.agent.manager.SecurityPolicyManager
import io.github.bokchidevchan.edm.shared.IEDMCallback
import io.github.bokchidevchan.edm.shared.IEDMInterface
import io.github.bokchidevchan.edm.shared.model.CommandRequest
import io.github.bokchidevchan.edm.shared.model.CommandResult
import io.github.bokchidevchan.edm.shared.model.CommandStatus
import io.github.bokchidevchan.edm.shared.model.CommandType
import io.github.bokchidevchan.edm.shared.model.ErrorCodes
import io.github.bokchidevchan.edm.shared.model.SecurityPolicy
import io.github.bokchidevchan.edm.shared.model.SystemMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@AndroidEntryPoint
class EDMService : Service() {

    @Inject
    lateinit var devicePolicyController: DevicePolicyController

    @Inject
    lateinit var securityPolicyManager: SecurityPolicyManager

    @Inject
    lateinit var metricsCollector: MetricsCollector

    @Inject
    lateinit var appInstallManager: AppInstallManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val callbacks = RemoteCallbackList<IEDMCallback>()
    private val pendingCommands = ConcurrentHashMap<String, CommandRequest>()

    private var kioskPackage: String? = null

    companion object {
        const val ACTION_START_SERVICE = "io.github.bokchidevchan.edm.action.START_SERVICE"
        const val ACTION_STOP_SERVICE = "io.github.bokchidevchan.edm.action.STOP_SERVICE"
        const val NOTIFICATION_ID = 1001
        const val SERVICE_VERSION = "1.0.0"
    }

    private val binder = object : IEDMInterface.Stub() {

        override fun registerCallback(callback: IEDMCallback?) {
            callback?.let {
                verifyCallerPermission()
                callbacks.register(it)
                Timber.d("Callback registered from UID: ${Binder.getCallingUid()}")
            }
        }

        override fun unregisterCallback(callback: IEDMCallback?) {
            callback?.let {
                callbacks.unregister(it)
                Timber.d("Callback unregistered from UID: ${Binder.getCallingUid()}")
            }
        }

        override fun executeCommand(request: CommandRequest?): CommandResult {
            verifyCallerPermission()
            request ?: return CommandResult.failure(
                "",
                ErrorCodes.INVALID_PAYLOAD,
                "Request is null"
            )

            return executeCommandInternal(request)
        }

        override fun executeCommandAsync(request: CommandRequest?): String {
            verifyCallerPermission()
            request ?: return ""

            val commandId = request.commandId
            pendingCommands[commandId] = request

            serviceScope.launch {
                val result = executeCommandInternal(request)
                pendingCommands.remove(commandId)
                notifyCommandCompleted(result)
            }

            return commandId
        }

        override fun getSystemMetrics(): SystemMetrics {
            verifyCallerPermission()
            return metricsCollector.collectMetrics()
        }

        override fun isDeviceOwner(): Boolean {
            verifyCallerPermission()
            return devicePolicyController.isDeviceOwner
        }

        override fun enableKioskMode(packageName: String?): Boolean {
            verifyCallerPermission()
            packageName ?: return false

            val success = devicePolicyController.enableKioskMode(packageName)
            if (success) {
                kioskPackage = packageName
            }
            return success
        }

        override fun disableKioskMode(): Boolean {
            verifyCallerPermission()
            val success = devicePolicyController.disableKioskMode()
            if (success) {
                kioskPackage = null
            }
            return success
        }

        override fun isKioskModeEnabled(): Boolean {
            verifyCallerPermission()
            return kioskPackage != null &&
                    devicePolicyController.isLockTaskPermitted(kioskPackage!!)
        }

        override fun installPackage(apkFd: ParcelFileDescriptor?, packageName: String?): Boolean {
            verifyCallerPermission()
            if (apkFd == null || packageName == null) return false
            return appInstallManager.installPackage(apkFd, packageName) != -1
        }

        override fun uninstallPackage(packageName: String?): Boolean {
            verifyCallerPermission()
            packageName ?: return false
            return appInstallManager.uninstallPackage(packageName)
        }

        override fun getManagedPackages(): String {
            verifyCallerPermission()
            val packages = appInstallManager.getInstalledPackages()
            return "[${packages.joinToString(",") { "\"$it\"" }}]"
        }

        override fun setSecurityPolicy(policyJson: String?): Boolean {
            verifyCallerPermission()
            policyJson ?: return false

            return try {
                val policy = SecurityPolicy.fromJson(policyJson)
                var result = false
                serviceScope.launch {
                    result = securityPolicyManager.applyPolicy(policy)
                }
                // For sync call, we assume success if parsing worked
                true
            } catch (e: Exception) {
                Timber.e(e, "Failed to apply security policy")
                false
            }
        }

        override fun getSecurityPolicy(): String? {
            verifyCallerPermission()
            var policy: SecurityPolicy? = null
            serviceScope.launch {
                policy = securityPolicyManager.getCurrentPolicy()
            }
            return policy?.toJson()
        }

        override fun lockDevice(): Boolean {
            verifyCallerPermission()
            return devicePolicyController.lockDevice()
        }

        override fun wipeDevice(flags: Int): Boolean {
            verifyCallerPermission()
            Timber.w("Wipe device requested with flags: $flags")
            return devicePolicyController.wipeDevice(flags)
        }

        override fun setWifiConfiguration(ssid: String?, password: String?, hidden: Boolean): Boolean {
            verifyCallerPermission()
            // WiFi configuration requires additional setup
            Timber.i("Set WiFi configuration: $ssid, hidden: $hidden")
            return true
        }

        override fun setWifiEnabled(enabled: Boolean): Boolean {
            verifyCallerPermission()
            // WiFi enable/disable requires system permission on newer Android versions
            Timber.i("Set WiFi enabled: $enabled")
            return true
        }

        override fun getServiceVersion(): String {
            return SERVICE_VERSION
        }

        override fun getDeviceId(): String {
            verifyCallerPermission()
            return android.provider.Settings.Secure.getString(
                contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: UUID.randomUUID().toString()
        }
    }

    private fun verifyCallerPermission() {
        val callingUid = Binder.getCallingUid()
        // Allow calls from same process
        if (callingUid == android.os.Process.myUid()) {
            return
        }

        // Verify signature permission
        val result = checkCallingPermission("io.github.bokchidevchan.edm.permission.BIND_EDM_SERVICE")
        if (result != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Timber.w("Permission denied for UID: $callingUid")
            throw SecurityException("Permission denied: BIND_EDM_SERVICE required")
        }
    }

    private fun executeCommandInternal(request: CommandRequest): CommandResult {
        Timber.i("Executing command: ${request.type}")
        val startTime = System.currentTimeMillis()

        return try {
            when (request.type) {
                CommandType.PING -> CommandResult.success(
                    request.commandId,
                    """{"pong":true,"timestamp":${System.currentTimeMillis()}}"""
                )

                CommandType.LOCK_DEVICE -> {
                    val success = devicePolicyController.lockDevice()
                    if (success) {
                        CommandResult.success(request.commandId)
                    } else {
                        CommandResult.failure(request.commandId, ErrorCodes.PERMISSION_DENIED, "Failed to lock device")
                    }
                }

                CommandType.ENABLE_KIOSK -> {
                    val payload = request.payload ?: return CommandResult.failure(
                        request.commandId, ErrorCodes.INVALID_PAYLOAD, "Package name required"
                    )
                    val packageName = extractPackageName(payload)
                    val success = devicePolicyController.enableKioskMode(packageName)
                    if (success) {
                        kioskPackage = packageName
                        CommandResult.success(request.commandId)
                    } else {
                        CommandResult.failure(request.commandId, ErrorCodes.NOT_DEVICE_OWNER, "Failed to enable kiosk mode")
                    }
                }

                CommandType.DISABLE_KIOSK -> {
                    val success = devicePolicyController.disableKioskMode()
                    if (success) {
                        kioskPackage = null
                        CommandResult.success(request.commandId)
                    } else {
                        CommandResult.failure(request.commandId, ErrorCodes.NOT_DEVICE_OWNER, "Failed to disable kiosk mode")
                    }
                }

                CommandType.GET_METRICS -> {
                    val metrics = metricsCollector.collectMetrics()
                    CommandResult.success(request.commandId, metricsToJson(metrics))
                }

                CommandType.SET_POLICY -> {
                    val payload = request.payload ?: return CommandResult.failure(
                        request.commandId, ErrorCodes.INVALID_PAYLOAD, "Policy JSON required"
                    )
                    try {
                        val policy = SecurityPolicy.fromJson(payload)
                        serviceScope.launch {
                            securityPolicyManager.applyPolicy(policy)
                        }
                        CommandResult.success(request.commandId)
                    } catch (e: Exception) {
                        CommandResult.failure(request.commandId, ErrorCodes.INVALID_PAYLOAD, "Invalid policy JSON: ${e.message}")
                    }
                }

                CommandType.GET_POLICY -> {
                    var policyJson: String? = null
                    serviceScope.launch {
                        policyJson = securityPolicyManager.getCurrentPolicy()?.toJson()
                    }
                    CommandResult.success(request.commandId, policyJson)
                }

                CommandType.UNINSTALL_APP -> {
                    val payload = request.payload ?: return CommandResult.failure(
                        request.commandId, ErrorCodes.INVALID_PAYLOAD, "Package name required"
                    )
                    val packageName = extractPackageName(payload)
                    val success = appInstallManager.uninstallPackage(packageName)
                    if (success) {
                        CommandResult.success(request.commandId)
                    } else {
                        CommandResult.failure(request.commandId, ErrorCodes.NOT_DEVICE_OWNER, "Failed to uninstall package")
                    }
                }

                CommandType.WIPE_DEVICE -> {
                    Timber.w("WIPE_DEVICE command received")
                    val success = devicePolicyController.wipeDevice(0)
                    if (success) {
                        CommandResult.success(request.commandId)
                    } else {
                        CommandResult.failure(request.commandId, ErrorCodes.NOT_DEVICE_OWNER, "Failed to wipe device")
                    }
                }

                else -> CommandResult.unsupported(request.commandId, request.type.name)
            }.copy(
                startedAt = startTime,
                completedAt = System.currentTimeMillis(),
                serverCommandId = request.serverCommandId
            )
        } catch (e: Exception) {
            Timber.e(e, "Command execution failed: ${request.type}")
            CommandResult.failure(
                request.commandId,
                ErrorCodes.UNKNOWN,
                e.message ?: "Unknown error",
                request.serverCommandId
            )
        }
    }

    private fun extractPackageName(payload: String): String {
        // Simple JSON parsing for {"packageName":"..."}
        val regex = """"packageName"\s*:\s*"([^"]+)"""".toRegex()
        return regex.find(payload)?.groupValues?.get(1) ?: payload
    }

    private fun metricsToJson(metrics: SystemMetrics): String {
        return """
        {
            "cpuUsage": ${metrics.cpuUsage},
            "totalRam": ${metrics.totalRam},
            "availableRam": ${metrics.availableRam},
            "totalStorage": ${metrics.totalStorage},
            "availableStorage": ${metrics.availableStorage},
            "batteryLevel": ${metrics.batteryLevel},
            "isCharging": ${metrics.isCharging},
            "batteryTemperature": ${metrics.batteryTemperature},
            "networkType": "${metrics.networkType}",
            "signalStrength": ${metrics.signalStrength},
            "wifiEnabled": ${metrics.wifiEnabled},
            "wifiSsid": ${metrics.wifiSsid?.let { "\"$it\"" } ?: "null"},
            "isScreenOn": ${metrics.isScreenOn},
            "timestamp": ${metrics.timestamp}
        }
        """.trimIndent()
    }

    private fun notifyCommandCompleted(result: CommandResult) {
        val n = callbacks.beginBroadcast()
        try {
            for (i in 0 until n) {
                try {
                    callbacks.getBroadcastItem(i).onCommandCompleted(result)
                } catch (e: RemoteException) {
                    Timber.w(e, "Failed to notify callback")
                }
            }
        } finally {
            callbacks.finishBroadcast()
        }
    }

    private fun notifyMetricsUpdated(metrics: SystemMetrics) {
        val n = callbacks.beginBroadcast()
        try {
            for (i in 0 until n) {
                try {
                    callbacks.getBroadcastItem(i).onMetricsUpdated(metrics)
                } catch (e: RemoteException) {
                    Timber.w(e, "Failed to notify callback")
                }
            }
        } finally {
            callbacks.finishBroadcast()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Timber.i("EDM Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                Timber.i("Stopping EDM Service")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForeground(NOTIFICATION_ID, createNotification())
                Timber.i("EDM Service started in foreground")
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder {
        Timber.d("Service bound")
        return binder
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        callbacks.kill()
        Timber.i("EDM Service destroyed")
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, AgentActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, EDMAgentApplication.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
