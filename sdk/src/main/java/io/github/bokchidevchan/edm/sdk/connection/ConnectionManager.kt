package io.github.bokchidevchan.edm.sdk.connection

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import io.github.bokchidevchan.edm.shared.IEDMCallback
import io.github.bokchidevchan.edm.shared.IEDMInterface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Manages connection to the EDM Agent service with automatic reconnection.
 */
class ConnectionManager(
    private val context: Context
) {
    companion object {
        private const val AGENT_PACKAGE = "io.github.bokchidevchan.edm.agent"
        private const val AGENT_SERVICE = "$AGENT_PACKAGE.service.EDMService"
        private const val BIND_ACTION = "io.github.bokchidevchan.edm.action.BIND_SERVICE"

        private const val MAX_RECONNECT_ATTEMPTS = 5
        private const val BASE_RECONNECT_DELAY_MS = 1000L
        private const val MAX_RECONNECT_DELAY_MS = 30000L
    }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var service: IEDMInterface? = null
    private val isBound = AtomicBoolean(false)
    private val reconnectAttempts = AtomicInteger(0)
    private val handler = Handler(Looper.getMainLooper())

    private var pendingCallback: IEDMCallback? = null

    val isConnected: Boolean
        get() = isBound.get() && service != null

    private val deathRecipient = IBinder.DeathRecipient {
        Timber.w("EDM Service died")
        handleServiceDeath()
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            Timber.i("Connected to EDM Service")
            service = IEDMInterface.Stub.asInterface(binder)
            isBound.set(true)
            reconnectAttempts.set(0)
            _connectionState.value = ConnectionState.Connected

            // Link to death recipient
            try {
                binder?.linkToDeath(deathRecipient, 0)
            } catch (e: Exception) {
                Timber.w(e, "Failed to link to death")
            }

            // Register pending callback
            pendingCallback?.let { callback ->
                try {
                    service?.registerCallback(callback)
                } catch (e: Exception) {
                    Timber.w(e, "Failed to register pending callback")
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Timber.w("Disconnected from EDM Service")
            service = null
            isBound.set(false)
            _connectionState.value = ConnectionState.Disconnected
        }

        override fun onBindingDied(name: ComponentName?) {
            Timber.w("Service binding died")
            handleServiceDeath()
        }

        override fun onNullBinding(name: ComponentName?) {
            Timber.e("Null binding from EDM Service")
            _connectionState.value = ConnectionState.Failed(FailureReason.BINDING_FAILED)
        }
    }

    /**
     * Connect to the EDM Agent service.
     * @return true if binding initiated successfully
     */
    fun connect(): Boolean {
        if (isBound.get()) {
            Timber.d("Already connected")
            return true
        }

        _connectionState.value = ConnectionState.Connecting

        val intent = Intent(BIND_ACTION).apply {
            setClassName(AGENT_PACKAGE, AGENT_SERVICE)
        }

        return try {
            val result = context.bindService(
                intent,
                serviceConnection,
                Context.BIND_AUTO_CREATE
            )

            if (!result) {
                Timber.e("Failed to bind to EDM Service")
                _connectionState.value = ConnectionState.Failed(FailureReason.SERVICE_NOT_FOUND)
            }

            result
        } catch (e: SecurityException) {
            Timber.e(e, "Permission denied to bind to EDM Service")
            _connectionState.value = ConnectionState.Failed(FailureReason.PERMISSION_DENIED)
            false
        } catch (e: Exception) {
            Timber.e(e, "Failed to bind to EDM Service")
            _connectionState.value = ConnectionState.Failed(FailureReason.UNKNOWN)
            false
        }
    }

    /**
     * Disconnect from the EDM Agent service.
     */
    fun disconnect() {
        handler.removeCallbacksAndMessages(null)

        pendingCallback?.let { callback ->
            try {
                service?.unregisterCallback(callback)
            } catch (e: Exception) {
                Timber.w(e, "Failed to unregister callback")
            }
            pendingCallback = null
        }

        service?.asBinder()?.unlinkToDeath(deathRecipient, 0)

        if (isBound.get()) {
            try {
                context.unbindService(serviceConnection)
            } catch (e: Exception) {
                Timber.w(e, "Error unbinding service")
            }
        }

        service = null
        isBound.set(false)
        reconnectAttempts.set(0)
        _connectionState.value = ConnectionState.Disconnected

        Timber.d("Disconnected from EDM Service")
    }

    /**
     * Register a callback for EDM events.
     */
    fun registerCallback(callback: IEDMCallback) {
        pendingCallback = callback
        if (isConnected) {
            try {
                service?.registerCallback(callback)
            } catch (e: Exception) {
                Timber.w(e, "Failed to register callback")
            }
        }
    }

    /**
     * Unregister a callback.
     */
    fun unregisterCallback(callback: IEDMCallback) {
        if (pendingCallback == callback) {
            pendingCallback = null
        }
        if (isConnected) {
            try {
                service?.unregisterCallback(callback)
            } catch (e: Exception) {
                Timber.w(e, "Failed to unregister callback")
            }
        }
    }

    /**
     * Execute a block with the service, returning null if not connected.
     */
    fun <T> withService(block: (IEDMInterface) -> T): T? {
        val currentService = service
        if (!isConnected || currentService == null) {
            Timber.w("Not connected to EDM Service")
            return null
        }

        return try {
            block(currentService)
        } catch (e: Exception) {
            Timber.e(e, "Error executing service call")
            null
        }
    }

    private fun handleServiceDeath() {
        service = null
        isBound.set(false)

        val attempts = reconnectAttempts.incrementAndGet()
        if (attempts <= MAX_RECONNECT_ATTEMPTS) {
            _connectionState.value = ConnectionState.Reconnecting
            scheduleReconnect(attempts)
        } else {
            Timber.e("Max reconnect attempts reached")
            _connectionState.value = ConnectionState.Failed(FailureReason.SERVICE_DIED)
        }
    }

    private fun scheduleReconnect(attempt: Int) {
        // Exponential backoff with jitter
        val delay = calculateBackoffDelay(attempt)
        Timber.d("Scheduling reconnect attempt $attempt in ${delay}ms")

        handler.postDelayed({
            if (!isBound.get()) {
                connect()
            }
        }, delay)
    }

    private fun calculateBackoffDelay(attempt: Int): Long {
        val exponentialDelay = BASE_RECONNECT_DELAY_MS * (1 shl (attempt - 1))
        val jitter = (Math.random() * 0.2 * exponentialDelay).toLong()
        return minOf(exponentialDelay + jitter, MAX_RECONNECT_DELAY_MS)
    }
}
