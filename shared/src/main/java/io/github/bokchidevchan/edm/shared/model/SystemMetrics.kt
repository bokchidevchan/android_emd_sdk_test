package io.github.bokchidevchan.edm.shared.model

import android.os.Parcel
import android.os.Parcelable

/**
 * System metrics data collected from the device.
 */
data class SystemMetrics(
    /** CPU usage percentage (0-100) */
    val cpuUsage: Float = 0f,

    /** Total RAM in bytes */
    val totalRam: Long = 0L,

    /** Available RAM in bytes */
    val availableRam: Long = 0L,

    /** Total internal storage in bytes */
    val totalStorage: Long = 0L,

    /** Available internal storage in bytes */
    val availableStorage: Long = 0L,

    /** Battery level percentage (0-100) */
    val batteryLevel: Int = 0,

    /** Whether device is charging */
    val isCharging: Boolean = false,

    /** Battery temperature in Celsius */
    val batteryTemperature: Float = 0f,

    /** Network type (WIFI, MOBILE, NONE) */
    val networkType: String = "NONE",

    /** Network signal strength (0-4) */
    val signalStrength: Int = 0,

    /** Whether WiFi is enabled */
    val wifiEnabled: Boolean = false,

    /** Connected WiFi SSID, null if not connected */
    val wifiSsid: String? = null,

    /** Screen on/off state */
    val isScreenOn: Boolean = false,

    /** Timestamp of metrics collection */
    val timestamp: Long = System.currentTimeMillis()
) : Parcelable {

    constructor(parcel: Parcel) : this(
        cpuUsage = parcel.readFloat(),
        totalRam = parcel.readLong(),
        availableRam = parcel.readLong(),
        totalStorage = parcel.readLong(),
        availableStorage = parcel.readLong(),
        batteryLevel = parcel.readInt(),
        isCharging = parcel.readByte() != 0.toByte(),
        batteryTemperature = parcel.readFloat(),
        networkType = parcel.readString() ?: "NONE",
        signalStrength = parcel.readInt(),
        wifiEnabled = parcel.readByte() != 0.toByte(),
        wifiSsid = parcel.readString(),
        isScreenOn = parcel.readByte() != 0.toByte(),
        timestamp = parcel.readLong()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeFloat(cpuUsage)
        parcel.writeLong(totalRam)
        parcel.writeLong(availableRam)
        parcel.writeLong(totalStorage)
        parcel.writeLong(availableStorage)
        parcel.writeInt(batteryLevel)
        parcel.writeByte(if (isCharging) 1 else 0)
        parcel.writeFloat(batteryTemperature)
        parcel.writeString(networkType)
        parcel.writeInt(signalStrength)
        parcel.writeByte(if (wifiEnabled) 1 else 0)
        parcel.writeString(wifiSsid)
        parcel.writeByte(if (isScreenOn) 1 else 0)
        parcel.writeLong(timestamp)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<SystemMetrics> {
        override fun createFromParcel(parcel: Parcel): SystemMetrics = SystemMetrics(parcel)
        override fun newArray(size: Int): Array<SystemMetrics?> = arrayOfNulls(size)
    }

    /** RAM usage percentage */
    val ramUsagePercent: Float
        get() = if (totalRam > 0) ((totalRam - availableRam).toFloat() / totalRam) * 100 else 0f

    /** Storage usage percentage */
    val storageUsagePercent: Float
        get() = if (totalStorage > 0) ((totalStorage - availableStorage).toFloat() / totalStorage) * 100 else 0f
}
