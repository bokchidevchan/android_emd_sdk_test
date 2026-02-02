package io.github.bokchidevchan.edm.shared.model

import android.os.Parcel
import android.os.Parcelable

/**
 * Status codes for command execution results.
 */
enum class CommandStatus {
    /** Command executed successfully */
    SUCCESS,

    /** Command failed to execute */
    FAILED,

    /** Command is pending execution */
    PENDING,

    /** Command is currently executing */
    IN_PROGRESS,

    /** Command was cancelled */
    CANCELLED,

    /** Command timed out */
    TIMEOUT,

    /** Command rejected (e.g., insufficient permissions) */
    REJECTED,

    /** Command type not supported */
    UNSUPPORTED
}

/**
 * Error codes for command failures.
 */
object ErrorCodes {
    const val NONE = 0
    const val UNKNOWN = 1
    const val PERMISSION_DENIED = 100
    const val NOT_DEVICE_OWNER = 101
    const val INVALID_PAYLOAD = 200
    const val INVALID_COMMAND = 201
    const val PACKAGE_NOT_FOUND = 300
    const val INSTALLATION_FAILED = 301
    const val NETWORK_ERROR = 400
    const val TIMEOUT = 500
    const val SERVICE_UNAVAILABLE = 600
}

/**
 * Result of a command execution.
 */
data class CommandResult(
    /** ID of the command this result is for */
    val commandId: String,

    /** Status of the command execution */
    val status: CommandStatus,

    /** Error code if status is FAILED */
    val errorCode: Int = ErrorCodes.NONE,

    /** Human-readable error message */
    val errorMessage: String? = null,

    /** JSON payload with command-specific result data */
    val resultData: String? = null,

    /** Timestamp when command started executing */
    val startedAt: Long = 0L,

    /** Timestamp when command completed */
    val completedAt: Long = System.currentTimeMillis(),

    /** Server-assigned command ID */
    val serverCommandId: String? = null
) : Parcelable {

    constructor(parcel: Parcel) : this(
        commandId = parcel.readString() ?: "",
        status = CommandStatus.valueOf(parcel.readString() ?: "FAILED"),
        errorCode = parcel.readInt(),
        errorMessage = parcel.readString(),
        resultData = parcel.readString(),
        startedAt = parcel.readLong(),
        completedAt = parcel.readLong(),
        serverCommandId = parcel.readString()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(commandId)
        parcel.writeString(status.name)
        parcel.writeInt(errorCode)
        parcel.writeString(errorMessage)
        parcel.writeString(resultData)
        parcel.writeLong(startedAt)
        parcel.writeLong(completedAt)
        parcel.writeString(serverCommandId)
    }

    override fun describeContents(): Int = 0

    /** Whether the command was successful */
    val isSuccess: Boolean
        get() = status == CommandStatus.SUCCESS

    /** Whether the command is still in progress */
    val isInProgress: Boolean
        get() = status == CommandStatus.PENDING || status == CommandStatus.IN_PROGRESS

    /** Execution duration in milliseconds */
    val durationMs: Long
        get() = if (startedAt > 0) completedAt - startedAt else 0

    companion object CREATOR : Parcelable.Creator<CommandResult> {
        override fun createFromParcel(parcel: Parcel): CommandResult = CommandResult(parcel)
        override fun newArray(size: Int): Array<CommandResult?> = arrayOfNulls(size)

        /**
         * Create a success result.
         */
        fun success(
            commandId: String,
            resultData: String? = null,
            serverCommandId: String? = null
        ): CommandResult = CommandResult(
            commandId = commandId,
            status = CommandStatus.SUCCESS,
            resultData = resultData,
            serverCommandId = serverCommandId
        )

        /**
         * Create a failure result.
         */
        fun failure(
            commandId: String,
            errorCode: Int,
            errorMessage: String,
            serverCommandId: String? = null
        ): CommandResult = CommandResult(
            commandId = commandId,
            status = CommandStatus.FAILED,
            errorCode = errorCode,
            errorMessage = errorMessage,
            serverCommandId = serverCommandId
        )

        /**
         * Create a pending result.
         */
        fun pending(commandId: String, serverCommandId: String? = null): CommandResult =
            CommandResult(
                commandId = commandId,
                status = CommandStatus.PENDING,
                serverCommandId = serverCommandId
            )

        /**
         * Create a rejected result for permission issues.
         */
        fun permissionDenied(commandId: String, message: String = "Permission denied"): CommandResult =
            CommandResult(
                commandId = commandId,
                status = CommandStatus.REJECTED,
                errorCode = ErrorCodes.PERMISSION_DENIED,
                errorMessage = message
            )

        /**
         * Create a result for unsupported commands.
         */
        fun unsupported(commandId: String, commandType: String): CommandResult =
            CommandResult(
                commandId = commandId,
                status = CommandStatus.UNSUPPORTED,
                errorCode = ErrorCodes.INVALID_COMMAND,
                errorMessage = "Command type '$commandType' is not supported"
            )
    }
}
