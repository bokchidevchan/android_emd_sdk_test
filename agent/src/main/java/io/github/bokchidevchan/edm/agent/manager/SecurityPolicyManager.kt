package io.github.bokchidevchan.edm.agent.manager

import android.content.Context
import android.os.UserManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.bokchidevchan.edm.shared.model.SecurityPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private val Context.policyDataStore: DataStore<Preferences> by preferencesDataStore(name = "security_policy")

/**
 * Manager for applying and tracking security policies on the device.
 */
@Singleton
class SecurityPolicyManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val devicePolicyController: DevicePolicyController
) {
    private val dataStore = context.policyDataStore

    companion object {
        private val POLICY_KEY = stringPreferencesKey("current_policy")
    }

    /**
     * Get the current policy as a Flow.
     */
    val currentPolicyFlow: Flow<SecurityPolicy?> = dataStore.data.map { preferences ->
        preferences[POLICY_KEY]?.let { json ->
            try {
                SecurityPolicy.fromJson(json)
            } catch (e: Exception) {
                Timber.e(e, "Failed to parse policy JSON")
                null
            }
        }
    }

    /**
     * Get the current policy.
     */
    suspend fun getCurrentPolicy(): SecurityPolicy? {
        return currentPolicyFlow.first()
    }

    /**
     * Apply a security policy to the device.
     */
    suspend fun applyPolicy(policy: SecurityPolicy): Boolean {
        Timber.i("Applying security policy: ${policy.name} (v${policy.version})")

        var success = true

        // Apply password policy
        if (!applyPasswordPolicy(policy)) {
            Timber.w("Failed to apply password policy")
            success = false
        }

        // Apply device restrictions
        if (!applyDeviceRestrictions(policy)) {
            Timber.w("Failed to apply device restrictions")
            success = false
        }

        // Apply app restrictions
        if (!applyAppRestrictions(policy)) {
            Timber.w("Failed to apply app restrictions")
            success = false
        }

        // Apply network restrictions
        if (!applyNetworkRestrictions(policy)) {
            Timber.w("Failed to apply network restrictions")
            success = false
        }

        // Save the policy
        savePolicy(policy)

        Timber.i("Policy applied with success: $success")
        return success
    }

    private fun applyPasswordPolicy(policy: SecurityPolicy): Boolean {
        var success = true

        if (policy.passwordMinLength > 0) {
            success = devicePolicyController.setPasswordMinimumLength(policy.passwordMinLength) && success
        }

        if (policy.maxFailedPasswordAttempts > 0) {
            success = devicePolicyController.setMaximumFailedPasswordsForWipe(policy.maxFailedPasswordAttempts) && success
        }

        return success
    }

    private fun applyDeviceRestrictions(policy: SecurityPolicy): Boolean {
        var success = true

        // Camera
        success = devicePolicyController.setCameraDisabled(policy.disableCamera) && success

        // Screen capture
        success = devicePolicyController.setScreenCaptureDisabled(policy.disableScreenCapture) && success

        // Only apply user restrictions if Device Owner
        if (devicePolicyController.isDeviceOwner) {
            // USB file transfer
            success = devicePolicyController.setUsbFileTransferDisabled(policy.disableUsbFileTransfer) && success

            // Bluetooth
            success = devicePolicyController.setBluetoothDisabled(policy.disableBluetooth) && success

            // Factory reset
            success = devicePolicyController.setFactoryResetDisabled(policy.disableFactoryReset) && success

            // Safe mode
            success = devicePolicyController.setSafeModeDisabled(policy.disableSafeMode) && success

            // Debugging
            if (policy.disableDebugging) {
                success = devicePolicyController.addUserRestriction(UserManager.DISALLOW_DEBUGGING_FEATURES) && success
            } else {
                success = devicePolicyController.clearUserRestriction(UserManager.DISALLOW_DEBUGGING_FEATURES) && success
            }

            // NFC
            if (policy.disableNfc) {
                success = devicePolicyController.addUserRestriction(UserManager.DISALLOW_OUTGOING_BEAM) && success
            } else {
                success = devicePolicyController.clearUserRestriction(UserManager.DISALLOW_OUTGOING_BEAM) && success
            }

            // Unknown sources
            if (policy.disableUnknownSources) {
                success = devicePolicyController.addUserRestriction(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES) && success
            } else {
                success = devicePolicyController.clearUserRestriction(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES) && success
            }
        }

        // Screen lock timeout
        if (policy.maxTimeToLockSeconds > 0) {
            success = devicePolicyController.setMaximumTimeToLock(policy.maxTimeToLockSeconds * 1000L) && success
        }

        return success
    }

    private fun applyAppRestrictions(policy: SecurityPolicy): Boolean {
        if (!devicePolicyController.isDeviceOwner) {
            return true
        }

        var success = true

        // Hide blocked apps
        for (packageName in policy.blockedApps) {
            success = devicePolicyController.setApplicationHidden(packageName, true) && success
        }

        // Block uninstallation if required
        if (policy.disableAppUninstall) {
            // Block uninstall for all allowed apps
            for (packageName in policy.allowedApps) {
                success = devicePolicyController.setUninstallBlocked(packageName, true) && success
            }
        }

        return success
    }

    private fun applyNetworkRestrictions(policy: SecurityPolicy): Boolean {
        if (!devicePolicyController.isDeviceOwner) {
            return true
        }

        var success = true

        // Disable WiFi configuration changes
        if (policy.disableWifi) {
            success = devicePolicyController.addUserRestriction(UserManager.DISALLOW_CONFIG_WIFI) && success
        } else {
            success = devicePolicyController.clearUserRestriction(UserManager.DISALLOW_CONFIG_WIFI) && success
        }

        // Disable mobile networks configuration
        if (policy.disableMobileData) {
            success = devicePolicyController.addUserRestriction(UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS) && success
        } else {
            success = devicePolicyController.clearUserRestriction(UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS) && success
        }

        return success
    }

    private suspend fun savePolicy(policy: SecurityPolicy) {
        dataStore.edit { preferences ->
            preferences[POLICY_KEY] = policy.toJson()
        }
        Timber.d("Policy saved to datastore")
    }

    /**
     * Clear the current policy.
     */
    suspend fun clearPolicy() {
        dataStore.edit { preferences ->
            preferences.remove(POLICY_KEY)
        }
        Timber.i("Policy cleared")
    }
}
