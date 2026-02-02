package io.github.bokchidevchan.edm.sdk.connection

/**
 * Represents the connection state to the EDM Agent service.
 */
sealed class ConnectionState {
    /**
     * Not connected to the service.
     */
    object Disconnected : ConnectionState()

    /**
     * Currently attempting to connect to the service.
     */
    object Connecting : ConnectionState()

    /**
     * Successfully connected to the service.
     */
    object Connected : ConnectionState()

    /**
     * Connection failed.
     */
    data class Failed(val reason: FailureReason) : ConnectionState()

    /**
     * Service died unexpectedly, attempting to reconnect.
     */
    object Reconnecting : ConnectionState()
}

/**
 * Reasons for connection failure.
 */
enum class FailureReason {
    /** Service not installed */
    SERVICE_NOT_FOUND,

    /** Permission denied to bind to service */
    PERMISSION_DENIED,

    /** Service binding failed */
    BINDING_FAILED,

    /** Connection timeout */
    TIMEOUT,

    /** Service died unexpectedly */
    SERVICE_DIED,

    /** Unknown error */
    UNKNOWN
}
