package com.example.controladoriotderiegoadistancia

/**
 * Enumerates all possible visual states of the irrigation system in the UI layer.
 *
 * Each state directly corresponds to a phase in the asynchronous command lifecycle:
 * User action -> Network I/O -> Server processing -> Confirmation/Error.
 *
 * The [label] property provides a human-readable Spanish string for display,
 * while the enum name itself serves as a serialization-safe key for DataStore persistence.
 */
enum class IrrigationStatus(val label: String) {
    OFF("Apagado"),
    SENDING_PULSE("Enviando pulso"),
    WAITING_CONFIRMATION("Esperando confirmacion"),
    IRRIGATION_ACTIVE("Riego activo"),
    IRRIGATION_STOPPED("Riego detenido"),
    SERVER_ERROR("Error de servidor"),
    TIMEOUT("Timeout")
}

/**
 * Immutable snapshot of the entire UI state for the irrigation control screen.
 *
 * This follows the Unidirectional Data Flow (UDF) pattern recommended by Google:
 *   Event -> ViewModel -> new IrrigationUiState -> UI recomposition
 *
 * Memory efficiency: Kotlin data classes use structural sharing via `copy()`.
 * When only one field changes, the JVM reuses references to unchanged fields,
 * minimizing garbage collection pressure on the LPDDR RAM.
 *
 * The [commandLogs] list is capped at 20 entries in the ViewModel to prevent
 * unbounded heap growth that could trigger the OOM Killer on low-RAM devices
 * (devices with <= 2GB LPDDR3/4).
 *
 * @property networkAvailable Reflects real-time connectivity status from ConnectivityManager.
 *   When false, the UI disables action buttons to prevent pointless I/O operations
 *   that would waste CPU cycles, radio power, and contribute to thermal throttling.
 */
data class IrrigationUiState(
    val status: IrrigationStatus = IrrigationStatus.OFF,
    val remoteState: RemoteIrrigationState = RemoteIrrigationState.OFF,
    val selectedDurationMinutes: Int = 5,
    val isBusy: Boolean = false,
    val message: String = "Sistema listo para enviar comandos.",
    val lastLatencyMs: Long? = null,
    val commandLogs: List<CommandLogEntry> = emptyList(),
    val canRetryLastCommand: Boolean = false,
    val networkAvailable: Boolean = true,
    val lifecycleState: AppLifecycleState = AppLifecycleState.FOREGROUND
) {
    /** Formatted latency for display in technical summary cards. */
    val lastLatencyText: String
        get() = lastLatencyMs?.let { "$it ms" } ?: "Sin medicion"

    /** Human-readable label for the confirmed remote device state. */
    val remoteStateLabel: String
        get() = remoteState.label

    /**
     * Determines if the "Activate" button should be enabled.
     * Disabled when: a command is in-flight, irrigation is already active,
     * or there is no network connectivity (prevents wasting radio/CPU resources).
     */
    val canActivate: Boolean
        get() = !isBusy && remoteState != RemoteIrrigationState.ACTIVE && networkAvailable

    /**
     * Determines if the "Stop" button should be enabled.
     * Same network-awareness logic as [canActivate].
     */
    val canStop: Boolean
        get() = !isBusy && remoteState != RemoteIrrigationState.OFF && networkAvailable

    /**
     * Contextual support text that changes based on the current status.
     * Displayed in the hero card and technical summary for user guidance.
     */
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

    /** Human-readable label for the current network connectivity status. */
    val networkStatusLabel: String
        get() = if (networkAvailable) "Conectado" else "Sin conexion"
}
