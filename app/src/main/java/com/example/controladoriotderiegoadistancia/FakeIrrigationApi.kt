package com.example.controladoriotderiegoadistancia

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/**
 * Simulates a remote IoT irrigation server for demonstration and testing purposes.
 *
 * In a real-world deployment, this class would be replaced by an HTTP client (Retrofit/Ktor)
 * communicating with a cloud backend (AWS IoT Core, Azure IoT Hub, or a custom REST API)
 * that controls physical hardware:
 *
 *   App -> HTTPS -> Cloud API Gateway -> MQTT Broker -> IoT Gateway (ESP32/RPi) -> Electrovalve relay
 *
 * Simulation details:
 * - 70% of commands succeed (realistic for unstable IoT field deployments)
 * - 15% of commands fail with a server error (simulates hardware faults)
 * - 15% of commands time out (simulates network congestion or gateway disconnection)
 * - Latency ranges from 1-5 seconds (normal) to 6-8 seconds (congested/timeout scenario)
 *
 * Threading model:
 * All methods are suspend functions that use [delay] instead of Thread.sleep().
 * This means they do NOT block any OS thread — they simply suspend the coroutine,
 * allowing the Dispatchers.Main thread to continue processing UI events.
 * This is the key mechanism that prevents ANR (Application Not Responding) errors
 * and keeps CPU utilization minimal (no spin-waiting = less thermal load on the SoC).
 *
 * Memory: This class maintains a single [remoteState] field (~16 bytes).
 * No buffers, bitmaps, or caches are allocated, keeping the RAM footprint negligible.
 */
class FakeIrrigationApi {

    // Maximum time to wait for the simulated server response before declaring a timeout.
    // In production, this would match the HTTP client's read timeout configuration.
    private val serverTimeoutMs = 5_500L

    // Tracks the "physical" state of the remote irrigation device.
    // In production, this state lives on the server; here we simulate it locally.
    private var remoteState: RemoteIrrigationState = RemoteIrrigationState.OFF

    /**
     * Dispatches a command to the simulated IoT server and returns a type-safe result.
     *
     * Uses [withTimeoutOrNull] from kotlinx.coroutines to implement a non-blocking timeout.
     * Under the hood, this creates a child coroutine with a deadline; if the deadline
     * expires, the child is cancelled (cooperative cancellation) and null is returned.
     * This is fundamentally different from blocking timeout mechanisms (e.g., Future.get())
     * which would hold an OS thread hostage, increasing memory pressure and thread contention.
     *
     * @param request The API request containing the command, duration, and auth token.
     * @return [IrrigationServerResult] — either Success, Error, or Timeout.
     * @throws IllegalArgumentException if the API token is blank (simulates auth validation).
     */
    suspend fun dispatch(request: IrrigationApiRequest): IrrigationServerResult {
        // Validate authentication token before processing.
        // In production, the server performs this check; here we simulate it client-side.
        require(request.token.isNotBlank()) { "Missing API key" }

        // Determine the outcome scenario using a random number generator.
        // Random.nextInt is thread-safe and does not require synchronization.
        val scenario = Random.nextInt(100)

        // Simulate network latency. High-latency scenarios (>=85) represent congested
        // network conditions where the cellular modem is struggling with signal quality.
        val simulatedLatency = if (scenario >= 85) {
            Random.nextLong(6_000L, 8_001L)
        } else {
            Random.nextLong(1_000L, 5_001L)
        }

        // withTimeoutOrNull suspends the coroutine for at most [serverTimeoutMs] milliseconds.
        // If delay(simulatedLatency) takes longer than the timeout, the inner block is cancelled
        // and null is returned — triggering the Timeout result path below.
        val response = withTimeoutOrNull(serverTimeoutMs) {
            delay(simulatedLatency)

            when {
                scenario < 70 -> buildSuccess(request, simulatedLatency)
                else -> buildError(request, simulatedLatency)
            }
        }

        return response?.toServerResult() ?: IrrigationServerResult.Timeout(
            latencyMs = serverTimeoutMs,
            remoteState = remoteState,
            message = "El servidor no respondio dentro del tiempo esperado."
        )
    }

    /**
     * Builds a successful API response and updates the simulated remote device state.
     */
    private fun buildSuccess(request: IrrigationApiRequest, latencyMs: Long): IrrigationApiResponse {
        remoteState = if (request.command == IrrigationCommandType.ACTIVATE.name) {
            RemoteIrrigationState.ACTIVE
        } else {
            RemoteIrrigationState.OFF
        }

        val message = if (request.command == IrrigationCommandType.ACTIVATE.name) {
            "Servidor confirma riego activo por ${request.durationMinutes} minutos."
        } else {
            "Servidor confirma que el riego fue detenido."
        }

        return IrrigationApiResponse(
            success = true,
            message = message,
            remoteState = remoteState,
            latencyMs = latencyMs
        )
    }

    /**
     * Builds an error API response. The remote device state is NOT changed on error,
     * reflecting that the physical electrovalve did not respond to the command.
     */
    private fun buildError(request: IrrigationApiRequest, latencyMs: Long): IrrigationApiResponse {
        val action = if (request.command == IrrigationCommandType.ACTIVATE.name) "activar" else "detener"

        return IrrigationApiResponse(
            success = false,
            message = "Error aleatorio del servidor al intentar $action el riego.",
            remoteState = remoteState,
            latencyMs = latencyMs
        )
    }

    /**
     * Extension function that maps the raw API response to the sealed result hierarchy.
     * This conversion boundary ensures the ViewModel never sees raw API types,
     * maintaining clean separation between the network and domain layers.
     */
    private fun IrrigationApiResponse.toServerResult(): IrrigationServerResult {
        return if (success) {
            IrrigationServerResult.Success(
                latencyMs = latencyMs,
                remoteState = remoteState,
                message = message
            )
        } else {
            IrrigationServerResult.Error(
                latencyMs = latencyMs,
                remoteState = remoteState,
                message = message
            )
        }
    }
}
