package io.github.bokchidevchan.edm.shared.model

import android.os.Parcel
import android.os.Parcelable

/**
 * Command types supported by the EDM service.
 */
enum class CommandType {
    // Device Control
    LOCK_DEVICE,
    UNLOCK_DEVICE,
    REBOOT,
    WIPE_DEVICE,

    // Kiosk Mode
    ENABLE_KIOSK,
    DISABLE_KIOSK,

    // App Management
    INSTALL_APP,
    UNINSTALL_APP,
    LAUNCH_APP,
    CLOSE_APP,

    // Policy Management
    SET_POLICY,
    GET_POLICY,

    // Network
    SET_WIFI,
    ENABLE_WIFI,
    DISABLE_WIFI,

    // Metrics
    GET_METRICS,
    START_METRICS_STREAM,
    STOP_METRICS_STREAM,

    // Misc
    PING,
    CUSTOM
}

/**
 * Priority levels for command execution.
 */
enum class CommandPriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL
}

/**
 * Represents a command request to be executed by the EDM service.
 */
data class CommandRequest(
    /** Unique identifier for this command */
    val commandId: String,

    /** Type of command to execute */
    val type: CommandType,

    /** Priority level */
    val priority: CommandPriority = CommandPriority.NORMAL,

    /** JSON payload with command-specific parameters */
    val payload: String? = null,

    /** Timestamp when command was created */
    val createdAt: Long = System.currentTimeMillis(),

    /** Server-assigned command ID for tracking */
    val serverCommandId: String? = null,

    /** Whether to queue command if service is busy */
    val queueIfBusy: Boolean = true,

    /** Timeout in milliseconds (0 = no timeout) */
    val timeoutMs: Long = 30000L
) : Parcelable {

    constructor(parcel: Parcel) : this(
        commandId = parcel.readString() ?: "",
        type = CommandType.valueOf(parcel.readString() ?: "PING"),
        priority = CommandPriority.valueOf(parcel.readString() ?: "NORMAL"),
        payload = parcel.readString(),
        createdAt = parcel.readLong(),
        serverCommandId = parcel.readString(),
        queueIfBusy = parcel.readByte() != 0.toByte(),
        timeoutMs = parcel.readLong()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(commandId)
        parcel.writeString(type.name)
        parcel.writeString(priority.name)
        parcel.writeString(payload)
        parcel.writeLong(createdAt)
        parcel.writeString(serverCommandId)
        parcel.writeByte(if (queueIfBusy) 1 else 0)
        parcel.writeLong(timeoutMs)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<CommandRequest> {
        override fun createFromParcel(parcel: Parcel): CommandRequest = CommandRequest(parcel)
        override fun newArray(size: Int): Array<CommandRequest?> = arrayOfNulls(size)

        /**
         * Create a simple ping command.
         */
        fun ping(): CommandRequest = CommandRequest(
            commandId = java.util.UUID.randomUUID().toString(),
            type = CommandType.PING
        )

        /**
         * Create a lock device command.
         */
        fun lockDevice(): CommandRequest = CommandRequest(
            commandId = java.util.UUID.randomUUID().toString(),
            type = CommandType.LOCK_DEVICE,
            priority = CommandPriority.HIGH
        )

        /**
         * Create an enable kiosk mode command.
         */
        fun enableKiosk(packageName: String): CommandRequest = CommandRequest(
            commandId = java.util.UUID.randomUUID().toString(),
            type = CommandType.ENABLE_KIOSK,
            payload = """{"packageName":"$packageName"}"""
        )

        /**
         * Create a disable kiosk mode command.
         */
        fun disableKiosk(): CommandRequest = CommandRequest(
            commandId = java.util.UUID.randomUUID().toString(),
            type = CommandType.DISABLE_KIOSK
        )

        /**
         * Create an install app command.
         */
        fun installApp(apkUrl: String, packageName: String): CommandRequest = CommandRequest(
            commandId = java.util.UUID.randomUUID().toString(),
            type = CommandType.INSTALL_APP,
            payload = """{"apkUrl":"$apkUrl","packageName":"$packageName"}"""
        )

        /**
         * Create an uninstall app command.
         */
        fun uninstallApp(packageName: String): CommandRequest = CommandRequest(
            commandId = java.util.UUID.randomUUID().toString(),
            type = CommandType.UNINSTALL_APP,
            payload = """{"packageName":"$packageName"}"""
        )
    }
}
