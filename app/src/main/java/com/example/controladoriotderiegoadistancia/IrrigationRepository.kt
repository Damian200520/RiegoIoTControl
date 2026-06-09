package com.example.controladoriotderiegoadistancia

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

class IrrigationRepository {

    // This is only a demo token to simulate authentication.
    // In production, credentials must not be hardcoded in the app.
    private val apiKey = "demo-irrigation-token"
    private val serverTimeoutMs = 5_500L
    private var remoteState: RemoteIrrigationState = RemoteIrrigationState.OFF

    suspend fun sendCommand(command: IrrigationCommand): IrrigationServerResult {
        validateApiKey()

        val scenario = Random.nextInt(100)
        val simulatedLatency = if (scenario >= 85) {
            Random.nextLong(6_000L, 8_001L)
        } else {
            Random.nextLong(1_000L, 5_001L)
        }

        val response = withTimeoutOrNull(serverTimeoutMs) {
            delay(simulatedLatency)

            when {
                scenario < 70 -> buildSuccess(command, simulatedLatency)
                else -> buildError(command, simulatedLatency)
            }
        }

        return response ?: IrrigationServerResult.Timeout(
            latencyMs = serverTimeoutMs,
            remoteState = remoteState,
            message = "El servidor no respondio dentro del tiempo esperado."
        )
    }

    private fun validateApiKey() {
        require(apiKey.isNotBlank()) { "Missing API key" }
    }

    private fun buildSuccess(command: IrrigationCommand, latencyMs: Long): IrrigationServerResult.Success {
        remoteState = when (command.type) {
            IrrigationCommandType.ACTIVATE -> RemoteIrrigationState.ACTIVE
            IrrigationCommandType.STOP -> RemoteIrrigationState.OFF
        }

        val message = when (command.type) {
            IrrigationCommandType.ACTIVATE -> "Servidor confirma riego activo por ${command.durationMinutes} minutos."
            IrrigationCommandType.STOP -> "Servidor confirma que el riego fue detenido."
        }

        return IrrigationServerResult.Success(
            latencyMs = latencyMs,
            remoteState = remoteState,
            message = message
        )
    }

    private fun buildError(command: IrrigationCommand, latencyMs: Long): IrrigationServerResult.Error {
        val action = when (command.type) {
            IrrigationCommandType.ACTIVATE -> "activar"
            IrrigationCommandType.STOP -> "detener"
        }

        return IrrigationServerResult.Error(
            latencyMs = latencyMs,
            remoteState = remoteState,
            message = "Error aleatorio del servidor al intentar $action el riego."
        )
    }
}
