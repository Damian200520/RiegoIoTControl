package com.example.controladoriotderiegoadistancia

/**
 * Defines the type of command that can be sent to the remote IoT irrigation controller.
 * Using an enum guarantees exhaustive matching in `when` expressions at compile time,
 * preventing unhandled command types from reaching the server layer.
 */
enum class IrrigationCommandType {
    /** Sends a logical pulse to activate the remote electrovalve for a given duration. */
    ACTIVATE,
    /** Sends a logical pulse to close the electrovalve and stop water flow. */
    STOP
}

/**
 * Represents a user-initiated irrigation command before it is serialized for the API.
 * This is a pure domain model with no framework dependencies (testable in isolation).
 *
 * Memory note: Kotlin data classes generate efficient equals/hashCode/copy methods.
 * The nullable [durationMinutes] avoids boxing overhead for STOP commands where
 * duration is irrelevant, keeping the object lightweight (~24 bytes on the heap).
 */
data class IrrigationCommand(
    val type: IrrigationCommandType,
    val durationMinutes: Int? = null
)

/**
 * DTO (Data Transfer Object) representing the HTTP request payload sent to the IoT server.
 * In a production environment, this would be serialized to JSON via Moshi/Gson
 * and sent over HTTPS with TLS 1.3 encryption.
 *
 * Security note: The [token] field simulates API key authentication.
 * In production, tokens must be stored in Android Keystore (hardware-backed
 * secure storage on devices with TEE/SE) and never hardcoded in source.
 */
data class IrrigationApiRequest(
    val command: String,
    val durationMinutes: Int?,
    val token: String
)

/**
 * DTO representing the HTTP response from the IoT server.
 * Contains the confirmed remote state and latency measurement for diagnostics.
 */
data class IrrigationApiResponse(
    val success: Boolean,
    val message: String,
    val remoteState: RemoteIrrigationState,
    val latencyMs: Long
)

/**
 * Represents the confirmed physical state of the remote irrigation device.
 * This state is authoritative — it reflects what the server reports, not what
 * the app requested. This prevents UI/server state drift.
 */
enum class RemoteIrrigationState(val label: String) {
    OFF("Apagado"),
    ACTIVE("Riego activo")
}

/**
 * Sealed class hierarchy for type-safe server response handling.
 *
 * Using a sealed class instead of exception-based error handling follows the
 * "Railway Oriented Programming" pattern: every possible outcome is explicitly
 * modeled as a data type, forcing the consumer (ViewModel) to handle all cases.
 *
 * This eliminates unchecked exceptions that could crash the app and trigger
 * an abrupt process termination by the Android runtime.
 *
 * All subclasses share [latencyMs] and [remoteState] for uniform diagnostics logging.
 */
sealed class IrrigationServerResult {
    /** Round-trip latency in milliseconds, measured from command dispatch to server response. */
    abstract val latencyMs: Long
    /** The authoritative remote device state as reported by the server. */
    abstract val remoteState: RemoteIrrigationState

    /**
     * Server acknowledged the command and the remote device state changed successfully.
     */
    data class Success(
        override val latencyMs: Long,
        override val remoteState: RemoteIrrigationState,
        val message: String
    ) : IrrigationServerResult()

    /**
     * Server received the command but reported an error (e.g., hardware fault,
     * electrovalve stuck, sensor malfunction on the physical IoT controller).
     */
    data class Error(
        override val latencyMs: Long,
        override val remoteState: RemoteIrrigationState,
        val message: String
    ) : IrrigationServerResult()

    /**
     * The server did not respond within the configured timeout window.
     * This may indicate network congestion, server overload, or a physical
     * disconnection between the cloud backend and the IoT gateway.
     */
    data class Timeout(
        override val latencyMs: Long,
        override val remoteState: RemoteIrrigationState,
        val message: String
    ) : IrrigationServerResult()
}
