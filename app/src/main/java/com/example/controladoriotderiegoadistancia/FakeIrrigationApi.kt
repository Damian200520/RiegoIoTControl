package com.example.controladoriotderiegoadistancia

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

class FakeIrrigationApi {

    private val serverTimeoutMs = 5_500L
    private var remoteState: RemoteIrrigationState = RemoteIrrigationState.OFF

    suspend fun dispatch(request: IrrigationApiRequest): IrrigationServerResult {
        require(request.token.isNotBlank()) { "Missing API key" }

        val scenario = Random.nextInt(100)
        val simulatedLatency = if (scenario >= 85) {
            Random.nextLong(6_000L, 8_001L)
        } else {
            Random.nextLong(1_000L, 5_001L)
        }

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

    private fun buildError(request: IrrigationApiRequest, latencyMs: Long): IrrigationApiResponse {
        val action = if (request.command == IrrigationCommandType.ACTIVATE.name) "activar" else "detener"

        return IrrigationApiResponse(
            success = false,
            message = "Error aleatorio del servidor al intentar $action el riego.",
            remoteState = remoteState,
            latencyMs = latencyMs
        )
    }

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
