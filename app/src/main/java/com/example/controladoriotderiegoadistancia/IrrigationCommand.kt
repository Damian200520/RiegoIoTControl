package com.example.controladoriotderiegoadistancia

enum class IrrigationCommandType {
    ACTIVATE,
    STOP
}

data class IrrigationCommand(
    val type: IrrigationCommandType,
    val durationMinutes: Int? = null
)

enum class RemoteIrrigationState(val label: String) {
    OFF("Apagado"),
    ACTIVE("Riego activo")
}

sealed class IrrigationServerResult {
    abstract val latencyMs: Long
    abstract val remoteState: RemoteIrrigationState

    data class Success(
        override val latencyMs: Long,
        override val remoteState: RemoteIrrigationState,
        val message: String
    ) : IrrigationServerResult()

    data class Error(
        override val latencyMs: Long,
        override val remoteState: RemoteIrrigationState,
        val message: String
    ) : IrrigationServerResult()

    data class Timeout(
        override val latencyMs: Long,
        override val remoteState: RemoteIrrigationState,
        val message: String
    ) : IrrigationServerResult()
}
