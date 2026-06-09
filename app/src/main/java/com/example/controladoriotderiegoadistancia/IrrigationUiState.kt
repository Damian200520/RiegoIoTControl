package com.example.controladoriotderiegoadistancia

enum class IrrigationStatus(val label: String) {
    OFF("Apagado"),
    SENDING_PULSE("Enviando pulso"),
    WAITING_CONFIRMATION("Esperando confirmacion"),
    IRRIGATION_ACTIVE("Riego activo"),
    IRRIGATION_STOPPED("Riego detenido"),
    SERVER_ERROR("Error de servidor"),
    TIMEOUT("Timeout")
}

data class IrrigationUiState(
    val status: IrrigationStatus = IrrigationStatus.OFF,
    val remoteState: RemoteIrrigationState = RemoteIrrigationState.OFF,
    val selectedDurationMinutes: Int = 5,
    val isBusy: Boolean = false,
    val message: String = "Sistema listo para enviar comandos.",
    val lastLatencyMs: Long? = null,
    val commandLogs: List<CommandLogEntry> = emptyList(),
    val canRetryLastCommand: Boolean = false
) {
    val lastLatencyText: String
        get() = lastLatencyMs?.let { "$it ms" } ?: "Sin medicion"

    val remoteStateLabel: String
        get() = remoteState.label

    val canActivate: Boolean
        get() = !isBusy && remoteState != RemoteIrrigationState.ACTIVE

    val canStop: Boolean
        get() = !isBusy && remoteState != RemoteIrrigationState.OFF

    val statusSupportText: String
        get() = when (status) {
            IrrigationStatus.OFF -> "Sistema listo para iniciar un nuevo ciclo de riego."
            IrrigationStatus.SENDING_PULSE -> "La app esta enviando el pulso logico al backend simulado."
            IrrigationStatus.WAITING_CONFIRMATION -> "Esperando respuesta asincrona del servidor de riego."
            IrrigationStatus.IRRIGATION_ACTIVE -> "El backend confirma que la valvula remota quedo activa."
            IrrigationStatus.IRRIGATION_STOPPED -> "El backend confirma que el riego se detuvo correctamente."
            IrrigationStatus.SERVER_ERROR -> "Se produjo un fallo remoto. Puedes revisar el historial y reintentar."
            IrrigationStatus.TIMEOUT -> "No llego respuesta a tiempo. Reintenta cuando la red se estabilice."
        }
}
