package io.github.bokchidevchan.edm.sdk.flow

import io.github.bokchidevchan.edm.sdk.connection.ConnectionManager
import io.github.bokchidevchan.edm.shared.IEDMCallback
import io.github.bokchidevchan.edm.shared.model.CommandResult
import io.github.bokchidevchan.edm.shared.model.SystemMetrics
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import timber.log.Timber

/**
 * Provides Flow-based access to metrics and command results.
 */
class MetricsFlow(
    private val connectionManager: ConnectionManager
) {
    private val _metricsFlow = MutableSharedFlow<SystemMetrics>(
        replay = 1,
        extraBufferCapacity = 10,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val metricsFlow: Flow<SystemMetrics> = _metricsFlow.asSharedFlow()

    private val _commandResultsFlow = MutableSharedFlow<CommandResult>(
        replay = 0,
        extraBufferCapacity = 20,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val commandResultsFlow: Flow<CommandResult> = _commandResultsFlow.asSharedFlow()

    private val _policyChangedFlow = MutableSharedFlow<String>(
        replay = 1,
        extraBufferCapacity = 5,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val policyChangedFlow: Flow<String> = _policyChangedFlow.asSharedFlow()

    private val _errorFlow = MutableSharedFlow<Pair<Int, String>>(
        replay = 0,
        extraBufferCapacity = 10,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val errorFlow: Flow<Pair<Int, String>> = _errorFlow.asSharedFlow()

    private val callback = object : IEDMCallback.Stub() {
        override fun onMetricsUpdated(metrics: SystemMetrics?) {
            metrics?.let {
                Timber.d("Metrics updated: battery=${it.batteryLevel}%, ram=${it.ramUsagePercent}%")
                _metricsFlow.tryEmit(it)
            }
        }

        override fun onCommandCompleted(result: CommandResult?) {
            result?.let {
                Timber.d("Command completed: ${it.commandId}, status=${it.status}")
                _commandResultsFlow.tryEmit(it)
            }
        }

        override fun onPolicyChanged(policyJson: String?) {
            policyJson?.let {
                Timber.d("Policy changed")
                _policyChangedFlow.tryEmit(it)
            }
        }

        override fun onError(errorCode: Int, message: String?) {
            Timber.e("Error from service: $errorCode - $message")
            _errorFlow.tryEmit(Pair(errorCode, message ?: "Unknown error"))
        }
    }

    init {
        connectionManager.registerCallback(callback)
    }

    /**
     * Cleanup resources.
     */
    fun dispose() {
        connectionManager.unregisterCallback(callback)
    }
}
