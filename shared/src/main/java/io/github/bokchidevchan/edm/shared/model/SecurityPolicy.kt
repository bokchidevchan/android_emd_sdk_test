package io.github.bokchidevchan.edm.shared.model

import android.os.Parcel
import android.os.Parcelable
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/**
 * Security policy configuration for managed devices.
 */
data class SecurityPolicy(
    /** Unique policy identifier */
    @SerializedName("id")
    val id: String = "",

    /** Policy version for tracking updates */
    @SerializedName("version")
    val version: Int = 1,

    /** Policy name for display */
    @SerializedName("name")
    val name: String = "",

    // ============== Password Policy ==============

    /** Minimum password length */
    @SerializedName("passwordMinLength")
    val passwordMinLength: Int = 6,

    /** Require at least one letter in password */
    @SerializedName("passwordRequireLetter")
    val passwordRequireLetter: Boolean = false,

    /** Require at least one digit in password */
    @SerializedName("passwordRequireDigit")
    val passwordRequireDigit: Boolean = false,

    /** Require at least one symbol in password */
    @SerializedName("passwordRequireSymbol")
    val passwordRequireSymbol: Boolean = false,

    /** Maximum failed password attempts before wipe */
    @SerializedName("maxFailedPasswordAttempts")
    val maxFailedPasswordAttempts: Int = 10,

    /** Password expiration in days (0 = never) */
    @SerializedName("passwordExpirationDays")
    val passwordExpirationDays: Int = 0,

    // ============== Device Restrictions ==============

    /** Disable camera */
    @SerializedName("disableCamera")
    val disableCamera: Boolean = false,

    /** Disable screen capture */
    @SerializedName("disableScreenCapture")
    val disableScreenCapture: Boolean = false,

    /** Disable USB file transfer */
    @SerializedName("disableUsbFileTransfer")
    val disableUsbFileTransfer: Boolean = false,

    /** Disable Bluetooth */
    @SerializedName("disableBluetooth")
    val disableBluetooth: Boolean = false,

    /** Disable NFC */
    @SerializedName("disableNfc")
    val disableNfc: Boolean = false,

    /** Disable location services */
    @SerializedName("disableLocation")
    val disableLocation: Boolean = false,

    /** Disable factory reset */
    @SerializedName("disableFactoryReset")
    val disableFactoryReset: Boolean = false,

    /** Disable safe mode boot */
    @SerializedName("disableSafeMode")
    val disableSafeMode: Boolean = false,

    /** Disable debugging/ADB */
    @SerializedName("disableDebugging")
    val disableDebugging: Boolean = false,

    // ============== App Restrictions ==============

    /** List of blocked package names */
    @SerializedName("blockedApps")
    val blockedApps: List<String> = emptyList(),

    /** List of allowed package names (whitelist mode if not empty) */
    @SerializedName("allowedApps")
    val allowedApps: List<String> = emptyList(),

    /** Disable installation from unknown sources */
    @SerializedName("disableUnknownSources")
    val disableUnknownSources: Boolean = true,

    /** Disable app uninstallation by user */
    @SerializedName("disableAppUninstall")
    val disableAppUninstall: Boolean = false,

    // ============== Network Restrictions ==============

    /** Disable mobile data */
    @SerializedName("disableMobileData")
    val disableMobileData: Boolean = false,

    /** Disable WiFi */
    @SerializedName("disableWifi")
    val disableWifi: Boolean = false,

    /** List of allowed WiFi SSIDs (empty = all allowed) */
    @SerializedName("allowedWifiNetworks")
    val allowedWifiNetworks: List<String> = emptyList(),

    /** VPN configuration (always-on VPN package name) */
    @SerializedName("alwaysOnVpnPackage")
    val alwaysOnVpnPackage: String? = null,

    // ============== Encryption ==============

    /** Require device encryption */
    @SerializedName("requireEncryption")
    val requireEncryption: Boolean = true,

    /** Require storage encryption */
    @SerializedName("requireStorageEncryption")
    val requireStorageEncryption: Boolean = false,

    // ============== Miscellaneous ==============

    /** Screen lock timeout in seconds */
    @SerializedName("screenLockTimeoutSeconds")
    val screenLockTimeoutSeconds: Int = 60,

    /** Maximum time to lock device in seconds */
    @SerializedName("maxTimeToLockSeconds")
    val maxTimeToLockSeconds: Int = 300,

    /** Timestamp when policy was last updated */
    @SerializedName("updatedAt")
    val updatedAt: Long = System.currentTimeMillis()
) : Parcelable {

    constructor(parcel: Parcel) : this(
        id = parcel.readString() ?: "",
        version = parcel.readInt(),
        name = parcel.readString() ?: "",
        passwordMinLength = parcel.readInt(),
        passwordRequireLetter = parcel.readByte() != 0.toByte(),
        passwordRequireDigit = parcel.readByte() != 0.toByte(),
        passwordRequireSymbol = parcel.readByte() != 0.toByte(),
        maxFailedPasswordAttempts = parcel.readInt(),
        passwordExpirationDays = parcel.readInt(),
        disableCamera = parcel.readByte() != 0.toByte(),
        disableScreenCapture = parcel.readByte() != 0.toByte(),
        disableUsbFileTransfer = parcel.readByte() != 0.toByte(),
        disableBluetooth = parcel.readByte() != 0.toByte(),
        disableNfc = parcel.readByte() != 0.toByte(),
        disableLocation = parcel.readByte() != 0.toByte(),
        disableFactoryReset = parcel.readByte() != 0.toByte(),
        disableSafeMode = parcel.readByte() != 0.toByte(),
        disableDebugging = parcel.readByte() != 0.toByte(),
        blockedApps = parcel.createStringArrayList() ?: emptyList(),
        allowedApps = parcel.createStringArrayList() ?: emptyList(),
        disableUnknownSources = parcel.readByte() != 0.toByte(),
        disableAppUninstall = parcel.readByte() != 0.toByte(),
        disableMobileData = parcel.readByte() != 0.toByte(),
        disableWifi = parcel.readByte() != 0.toByte(),
        allowedWifiNetworks = parcel.createStringArrayList() ?: emptyList(),
        alwaysOnVpnPackage = parcel.readString(),
        requireEncryption = parcel.readByte() != 0.toByte(),
        requireStorageEncryption = parcel.readByte() != 0.toByte(),
        screenLockTimeoutSeconds = parcel.readInt(),
        maxTimeToLockSeconds = parcel.readInt(),
        updatedAt = parcel.readLong()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(id)
        parcel.writeInt(version)
        parcel.writeString(name)
        parcel.writeInt(passwordMinLength)
        parcel.writeByte(if (passwordRequireLetter) 1 else 0)
        parcel.writeByte(if (passwordRequireDigit) 1 else 0)
        parcel.writeByte(if (passwordRequireSymbol) 1 else 0)
        parcel.writeInt(maxFailedPasswordAttempts)
        parcel.writeInt(passwordExpirationDays)
        parcel.writeByte(if (disableCamera) 1 else 0)
        parcel.writeByte(if (disableScreenCapture) 1 else 0)
        parcel.writeByte(if (disableUsbFileTransfer) 1 else 0)
        parcel.writeByte(if (disableBluetooth) 1 else 0)
        parcel.writeByte(if (disableNfc) 1 else 0)
        parcel.writeByte(if (disableLocation) 1 else 0)
        parcel.writeByte(if (disableFactoryReset) 1 else 0)
        parcel.writeByte(if (disableSafeMode) 1 else 0)
        parcel.writeByte(if (disableDebugging) 1 else 0)
        parcel.writeStringList(blockedApps)
        parcel.writeStringList(allowedApps)
        parcel.writeByte(if (disableUnknownSources) 1 else 0)
        parcel.writeByte(if (disableAppUninstall) 1 else 0)
        parcel.writeByte(if (disableMobileData) 1 else 0)
        parcel.writeByte(if (disableWifi) 1 else 0)
        parcel.writeStringList(allowedWifiNetworks)
        parcel.writeString(alwaysOnVpnPackage)
        parcel.writeByte(if (requireEncryption) 1 else 0)
        parcel.writeByte(if (requireStorageEncryption) 1 else 0)
        parcel.writeInt(screenLockTimeoutSeconds)
        parcel.writeInt(maxTimeToLockSeconds)
        parcel.writeLong(updatedAt)
    }

    override fun describeContents(): Int = 0

    /**
     * Convert to JSON string.
     */
    fun toJson(): String = Gson().toJson(this)

    companion object CREATOR : Parcelable.Creator<SecurityPolicy> {
        override fun createFromParcel(parcel: Parcel): SecurityPolicy = SecurityPolicy(parcel)
        override fun newArray(size: Int): Array<SecurityPolicy?> = arrayOfNulls(size)

        /**
         * Parse from JSON string.
         */
        fun fromJson(json: String): SecurityPolicy = Gson().fromJson(json, SecurityPolicy::class.java)

        /**
         * Create a default (minimal) policy.
         */
        fun default(): SecurityPolicy = SecurityPolicy(
            id = "default",
            name = "Default Policy"
        )

        /**
         * Create a high security policy.
         */
        fun highSecurity(): SecurityPolicy = SecurityPolicy(
            id = "high-security",
            name = "High Security Policy",
            passwordMinLength = 8,
            passwordRequireLetter = true,
            passwordRequireDigit = true,
            passwordRequireSymbol = true,
            maxFailedPasswordAttempts = 5,
            passwordExpirationDays = 90,
            disableCamera = true,
            disableScreenCapture = true,
            disableUsbFileTransfer = true,
            disableDebugging = true,
            disableUnknownSources = true,
            requireEncryption = true,
            requireStorageEncryption = true,
            screenLockTimeoutSeconds = 30,
            maxTimeToLockSeconds = 60
        )

        /**
         * Create a kiosk policy.
         */
        fun kiosk(allowedPackages: List<String>): SecurityPolicy = SecurityPolicy(
            id = "kiosk",
            name = "Kiosk Policy",
            disableCamera = true,
            disableScreenCapture = true,
            disableUsbFileTransfer = true,
            disableDebugging = true,
            disableFactoryReset = true,
            disableSafeMode = true,
            disableUnknownSources = true,
            disableAppUninstall = true,
            allowedApps = allowedPackages,
            screenLockTimeoutSeconds = 0,
            maxTimeToLockSeconds = 0
        )
    }
}
