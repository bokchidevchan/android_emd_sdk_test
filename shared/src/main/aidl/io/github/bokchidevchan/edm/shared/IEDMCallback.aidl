package io.github.bokchidevchan.edm.shared;

import io.github.bokchidevchan.edm.shared.model.SystemMetrics;
import io.github.bokchidevchan.edm.shared.model.CommandResult;

/**
 * Callback interface for EDM events.
 * Implemented by SDK clients to receive asynchronous updates.
 */
interface IEDMCallback {
    /**
     * Called when system metrics are updated.
     * @param metrics The latest system metrics
     */
    void onMetricsUpdated(in SystemMetrics metrics);

    /**
     * Called when a command execution is completed.
     * @param result The result of the command execution
     */
    void onCommandCompleted(in CommandResult result);

    /**
     * Called when the device policy state changes.
     * @param policyJson JSON string containing the current policy state
     */
    void onPolicyChanged(String policyJson);

    /**
     * Called when an error occurs in the service.
     * @param errorCode The error code
     * @param message The error message
     */
    void onError(int errorCode, String message);
}
