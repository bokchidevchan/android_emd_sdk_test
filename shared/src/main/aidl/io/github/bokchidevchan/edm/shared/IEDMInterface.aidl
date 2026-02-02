package io.github.bokchidevchan.edm.shared;

import io.github.bokchidevchan.edm.shared.IEDMCallback;
import io.github.bokchidevchan.edm.shared.model.CommandRequest;
import io.github.bokchidevchan.edm.shared.model.CommandResult;
import io.github.bokchidevchan.edm.shared.model.SystemMetrics;

/**
 * Main AIDL interface for EDM (Enterprise Device Management) service.
 * Provides device management capabilities through IPC.
 */
interface IEDMInterface {
    // ============== Callback Management ==============

    /**
     * Register a callback to receive async events.
     * @param callback The callback implementation
     */
    void registerCallback(IEDMCallback callback);

    /**
     * Unregister a previously registered callback.
     * @param callback The callback to remove
     */
    void unregisterCallback(IEDMCallback callback);

    // ============== Command Execution ==============

    /**
     * Execute a command synchronously.
     * @param request The command request details
     * @return The result of the command execution
     */
    CommandResult executeCommand(in CommandRequest request);

    /**
     * Execute a command asynchronously.
     * Result will be delivered via IEDMCallback.onCommandCompleted().
     * @param request The command request details
     * @return Request ID for tracking
     */
    String executeCommandAsync(in CommandRequest request);

    // ============== Device Metrics ==============

    /**
     * Get current system metrics.
     * @return Current system metrics snapshot
     */
    SystemMetrics getSystemMetrics();

    /**
     * Check if the agent service is running as Device Owner.
     * @return true if running as Device Owner
     */
    boolean isDeviceOwner();

    // ============== Kiosk Mode ==============

    /**
     * Enable kiosk mode with the specified package.
     * Requires Device Owner privileges.
     * @param packageName The package to lock in foreground
     * @return true if successfully enabled
     */
    boolean enableKioskMode(String packageName);

    /**
     * Disable kiosk mode.
     * @return true if successfully disabled
     */
    boolean disableKioskMode();

    /**
     * Check if kiosk mode is currently enabled.
     * @return true if kiosk mode is active
     */
    boolean isKioskModeEnabled();

    // ============== App Management ==============

    /**
     * Install an APK silently (Device Owner only).
     * @param apkFd File descriptor for the APK
     * @param packageName Expected package name for verification
     * @return true if installation started successfully
     */
    boolean installPackage(in ParcelFileDescriptor apkFd, String packageName);

    /**
     * Uninstall a package silently (Device Owner only).
     * @param packageName The package to uninstall
     * @return true if uninstallation started successfully
     */
    boolean uninstallPackage(String packageName);

    /**
     * Get list of installed packages managed by EDM.
     * @return JSON array of package info
     */
    String getManagedPackages();

    // ============== Security Policy ==============

    /**
     * Apply a security policy to the device.
     * @param policyJson JSON string containing policy configuration
     * @return true if policy applied successfully
     */
    boolean setSecurityPolicy(String policyJson);

    /**
     * Get the current security policy.
     * @return JSON string of current policy, or null if none set
     */
    String getSecurityPolicy();

    // ============== Device Lock ==============

    /**
     * Lock the device immediately.
     * @return true if lock command sent successfully
     */
    boolean lockDevice();

    /**
     * Wipe the device (factory reset).
     * Requires Device Owner privileges.
     * WARNING: This is destructive and cannot be undone.
     * @param flags Wipe flags (e.g., WIPE_EXTERNAL_STORAGE)
     * @return true if wipe initiated
     */
    boolean wipeDevice(int flags);

    // ============== Network Policy ==============

    /**
     * Set WiFi configuration.
     * @param ssid Network SSID
     * @param password Network password (WPA/WPA2)
     * @param hidden Whether the network is hidden
     * @return true if configuration applied
     */
    boolean setWifiConfiguration(String ssid, String password, boolean hidden);

    /**
     * Enable or disable WiFi.
     * @param enabled true to enable, false to disable
     * @return true if successful
     */
    boolean setWifiEnabled(boolean enabled);

    // ============== Service Status ==============

    /**
     * Get the service version.
     * @return Version string
     */
    String getServiceVersion();

    /**
     * Get device unique identifier.
     * @return Device ID used for server communication
     */
    String getDeviceId();
}
