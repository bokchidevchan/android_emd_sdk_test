package io.github.bokchidevchan.edm.agent.manager

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.UserManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.bokchidevchan.edm.agent.receiver.EDMDeviceAdminReceiver
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Controller for Device Policy Manager operations.
 * Handles Device Owner and Device Admin functionality.
 */
@Singleton
class DevicePolicyController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val devicePolicyManager: DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    private val adminComponent: ComponentName =
        EDMDeviceAdminReceiver.getComponentName(context)

    /**
     * Check if this app is the Device Owner.
     */
    val isDeviceOwner: Boolean
        get() = devicePolicyManager.isDeviceOwnerApp(context.packageName)

    /**
     * Check if this app is a Device Admin.
     */
    val isDeviceAdmin: Boolean
        get() = devicePolicyManager.isAdminActive(adminComponent)

    // ============== Device Lock ==============

    /**
     * Lock the device immediately.
     */
    fun lockDevice(): Boolean {
        return try {
            devicePolicyManager.lockNow()
            Timber.i("Device locked")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to lock device")
            false
        }
    }

    /**
     * Wipe the device (factory reset).
     * WARNING: This is destructive!
     */
    fun wipeDevice(flags: Int = 0): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot wipe device: not device owner")
            return false
        }

        return try {
            devicePolicyManager.wipeDevice(flags)
            Timber.w("Device wipe initiated")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to wipe device")
            false
        }
    }

    // ============== Kiosk Mode ==============

    /**
     * Enable kiosk mode (lock task mode) for a package.
     */
    fun enableKioskMode(packageName: String): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot enable kiosk mode: not device owner")
            return false
        }

        return try {
            // Set the package as a lock task package
            devicePolicyManager.setLockTaskPackages(adminComponent, arrayOf(packageName))

            // Set lock task features
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                devicePolicyManager.setLockTaskFeatures(
                    adminComponent,
                    DevicePolicyManager.LOCK_TASK_FEATURE_NONE
                )
            }

            Timber.i("Kiosk mode enabled for: $packageName")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to enable kiosk mode")
            false
        }
    }

    /**
     * Disable kiosk mode.
     */
    fun disableKioskMode(): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot disable kiosk mode: not device owner")
            return false
        }

        return try {
            devicePolicyManager.setLockTaskPackages(adminComponent, emptyArray())
            Timber.i("Kiosk mode disabled")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to disable kiosk mode")
            false
        }
    }

    /**
     * Check if a package is allowed to run in lock task mode.
     */
    fun isLockTaskPermitted(packageName: String): Boolean {
        return devicePolicyManager.isLockTaskPermitted(packageName)
    }

    // ============== Camera ==============

    /**
     * Enable or disable the camera.
     */
    fun setCameraDisabled(disabled: Boolean): Boolean {
        return try {
            devicePolicyManager.setCameraDisabled(adminComponent, disabled)
            Timber.i("Camera disabled: $disabled")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to set camera disabled")
            false
        }
    }

    /**
     * Check if camera is disabled.
     */
    fun isCameraDisabled(): Boolean {
        return devicePolicyManager.getCameraDisabled(adminComponent)
    }

    // ============== Screen Capture ==============

    /**
     * Enable or disable screen capture.
     */
    fun setScreenCaptureDisabled(disabled: Boolean): Boolean {
        return try {
            devicePolicyManager.setScreenCaptureDisabled(adminComponent, disabled)
            Timber.i("Screen capture disabled: $disabled")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to set screen capture disabled")
            false
        }
    }

    /**
     * Check if screen capture is disabled.
     */
    fun isScreenCaptureDisabled(): Boolean {
        return devicePolicyManager.getScreenCaptureDisabled(adminComponent)
    }

    // ============== User Restrictions ==============

    /**
     * Add a user restriction.
     */
    fun addUserRestriction(restriction: String): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot add user restriction: not device owner")
            return false
        }

        return try {
            devicePolicyManager.addUserRestriction(adminComponent, restriction)
            Timber.i("User restriction added: $restriction")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to add user restriction")
            false
        }
    }

    /**
     * Remove a user restriction.
     */
    fun clearUserRestriction(restriction: String): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot clear user restriction: not device owner")
            return false
        }

        return try {
            devicePolicyManager.clearUserRestriction(adminComponent, restriction)
            Timber.i("User restriction cleared: $restriction")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to clear user restriction")
            false
        }
    }

    /**
     * Disable factory reset.
     */
    fun setFactoryResetDisabled(disabled: Boolean): Boolean {
        return if (disabled) {
            addUserRestriction(UserManager.DISALLOW_FACTORY_RESET)
        } else {
            clearUserRestriction(UserManager.DISALLOW_FACTORY_RESET)
        }
    }

    /**
     * Disable safe mode boot.
     */
    fun setSafeModeDisabled(disabled: Boolean): Boolean {
        return if (disabled) {
            addUserRestriction(UserManager.DISALLOW_SAFE_BOOT)
        } else {
            clearUserRestriction(UserManager.DISALLOW_SAFE_BOOT)
        }
    }

    /**
     * Disable USB file transfer.
     */
    fun setUsbFileTransferDisabled(disabled: Boolean): Boolean {
        return if (disabled) {
            addUserRestriction(UserManager.DISALLOW_USB_FILE_TRANSFER)
        } else {
            clearUserRestriction(UserManager.DISALLOW_USB_FILE_TRANSFER)
        }
    }

    /**
     * Disable Bluetooth.
     */
    fun setBluetoothDisabled(disabled: Boolean): Boolean {
        return if (disabled) {
            addUserRestriction(UserManager.DISALLOW_BLUETOOTH)
        } else {
            clearUserRestriction(UserManager.DISALLOW_BLUETOOTH)
        }
    }

    // ============== App Management ==============

    /**
     * Set a package as hidden (app will not appear in launcher).
     */
    fun setApplicationHidden(packageName: String, hidden: Boolean): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot hide application: not device owner")
            return false
        }

        return try {
            devicePolicyManager.setApplicationHidden(adminComponent, packageName, hidden)
            Timber.i("Application $packageName hidden: $hidden")
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to set application hidden")
            false
        }
    }

    /**
     * Block uninstallation of a package.
     */
    fun setUninstallBlocked(packageName: String, blocked: Boolean): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot block uninstall: not device owner")
            return false
        }

        return try {
            devicePolicyManager.setUninstallBlocked(adminComponent, packageName, blocked)
            Timber.i("Application $packageName uninstall blocked: $blocked")
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to set uninstall blocked")
            false
        }
    }

    /**
     * Enable system apps that were disabled by default.
     */
    fun enableSystemApp(packageName: String): Boolean {
        if (!isDeviceOwner) {
            Timber.e("Cannot enable system app: not device owner")
            return false
        }

        return try {
            devicePolicyManager.enableSystemApp(adminComponent, packageName)
            Timber.i("System app enabled: $packageName")
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to enable system app")
            false
        }
    }

    /**
     * Enable system apps by intent.
     */
    fun enableSystemApps(intent: Intent): Int {
        if (!isDeviceOwner) {
            Timber.e("Cannot enable system apps: not device owner")
            return 0
        }

        return try {
            val count = devicePolicyManager.enableSystemApp(adminComponent, intent)
            Timber.i("Enabled $count system apps")
            count
        } catch (e: Exception) {
            Timber.e(e, "Failed to enable system apps")
            0
        }
    }

    // ============== Password Policy ==============

    /**
     * Set minimum password length.
     */
    fun setPasswordMinimumLength(length: Int): Boolean {
        return try {
            devicePolicyManager.setPasswordMinimumLength(adminComponent, length)
            Timber.i("Password minimum length set to: $length")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to set password minimum length")
            false
        }
    }

    /**
     * Set maximum failed password attempts before wipe.
     */
    fun setMaximumFailedPasswordsForWipe(attempts: Int): Boolean {
        return try {
            devicePolicyManager.setMaximumFailedPasswordsForWipe(adminComponent, attempts)
            Timber.i("Maximum failed passwords for wipe set to: $attempts")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to set maximum failed passwords")
            false
        }
    }

    /**
     * Set maximum time to lock.
     */
    fun setMaximumTimeToLock(timeMs: Long): Boolean {
        return try {
            devicePolicyManager.setMaximumTimeToLock(adminComponent, timeMs)
            Timber.i("Maximum time to lock set to: $timeMs ms")
            true
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to set maximum time to lock")
            false
        }
    }

    // ============== Device Info ==============

    /**
     * Get device serial number (Device Owner only).
     */
    fun getDeviceSerialNumber(): String? {
        if (!isDeviceOwner) {
            return null
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Build.getSerial()
            } else {
                @Suppress("DEPRECATION")
                Build.SERIAL
            }
        } catch (e: SecurityException) {
            Timber.e(e, "Failed to get serial number")
            null
        }
    }
}
