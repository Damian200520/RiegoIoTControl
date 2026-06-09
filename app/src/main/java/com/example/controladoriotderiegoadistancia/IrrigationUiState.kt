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
    val selectedDurationMinutes: Int = 5,
    val isBusy: Boolean = false,
    val message: String = "Sistema listo para enviar comandos.",
    val lastLatencyMs: Long? = null,
    val remoteStateLabel: String = "Apagado",
    val commandLogs: List<CommandLogEntry> = emptyList()
) {
    val lastLatencyText: String
        get() = lastLatencyMs?.let { "$it ms" } ?: "Sin medicion"
}
