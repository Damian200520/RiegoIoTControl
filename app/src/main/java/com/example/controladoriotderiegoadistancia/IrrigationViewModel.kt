package com.example.controladoriotderiegoadistancia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class IrrigationViewModel(
    private val repository: IrrigationRepository = IrrigationRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(IrrigationUiState())
    val uiState: StateFlow<IrrigationUiState> = _uiState.asStateFlow()

    private var currentJob: Job? = null

    fun updateDuration(durationMinutes: Int) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(selectedDurationMinutes = durationMinutes) }
    }

    fun activateIrrigation() {
        val duration = _uiState.value.selectedDurationMinutes
        sendCommand(IrrigationCommand(IrrigationCommandType.ACTIVATE, duration))
    }

    fun stopIrrigation() {
        sendCommand(IrrigationCommand(IrrigationCommandType.STOP))
    }

    private fun sendCommand(command: IrrigationCommand) {
        if (currentJob?.isActive == true) return

        currentJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    status = IrrigationStatus.SENDING_PULSE,
                    isBusy = true,
                    message = buildPulseMessage(command)
                )
            }

            // Keep the sending state visible in the demo.
            delay(350)

            _uiState.update {
                it.copy(
                    status = IrrigationStatus.WAITING_CONFIRMATION,
                    message = "Esperando confirmacion del servidor IoT simulado."
                )
            }

            val result = repository.sendCommand(command)
            applyServerResult(command, result)
        }
    }

    private fun applyServerResult(command: IrrigationCommand, result: IrrigationServerResult) {
        when (result) {
            is IrrigationServerResult.Success -> {
                _uiState.update {
                    it.copy(
                        status = if (result.remoteState == RemoteIrrigationState.ACTIVE) {
                            IrrigationStatus.IRRIGATION_ACTIVE
                        } else {
                            IrrigationStatus.IRRIGATION_STOPPED
                        },
                        isBusy = false,
                        message = result.message,
                        lastLatencyMs = result.latencyMs,
                        remoteStateLabel = result.remoteState.label,
                        commandLogs = appendLog(it.commandLogs, command, "Exito", result.message, result.latencyMs)
                    )
                }
            }

            is IrrigationServerResult.Error -> {
                _uiState.update {
                    it.copy(
                        status = IrrigationStatus.SERVER_ERROR,
                        isBusy = false,
                        message = result.message,
                        lastLatencyMs = result.latencyMs,
                        remoteStateLabel = result.remoteState.label,
                        commandLogs = appendLog(it.commandLogs, command, "Error", result.message, result.latencyMs)
                    )
                }
            }

            is IrrigationServerResult.Timeout -> {
                _uiState.update {
                    it.copy(
                        status = IrrigationStatus.TIMEOUT,
                        isBusy = false,
                        message = result.message,
                        lastLatencyMs = result.latencyMs,
                        remoteStateLabel = result.remoteState.label,
                        commandLogs = appendLog(it.commandLogs, command, "Timeout", result.message, result.latencyMs)
                    )
                }
            }
        }
    }

    private fun buildPulseMessage(command: IrrigationCommand): String = when (command.type) {
        IrrigationCommandType.ACTIVATE -> "Enviando pulso logico para activar riego ${command.durationMinutes} minutos."
        IrrigationCommandType.STOP -> "Enviando pulso logico para detener el riego."
    }

    private fun appendLog(
        currentLogs: List<CommandLogEntry>,
        command: IrrigationCommand,
        outcome: String,
        message: String,
        latencyMs: Long
    ): List<CommandLogEntry> {
        val title = when (command.type) {
            IrrigationCommandType.ACTIVATE -> "ACTIVAR ${command.durationMinutes} min"
            IrrigationCommandType.STOP -> "DETENER"
        }

        val detail = "$outcome | $message | Latencia: ${latencyMs} ms"
        return listOf(CommandLogEntry(title = title, detail = detail)) + currentLogs.take(9)
    }

    override fun onCleared() {
        currentJob?.cancel()
        super.onCleared()
    }
}
