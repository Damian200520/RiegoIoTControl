package com.example.controladoriotderiegoadistancia

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class IrrigationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = IrrigationRepository()
    private val preferences = IrrigationPreferences(application.applicationContext)

    private val _uiState = MutableStateFlow(IrrigationUiState())
    val uiState: StateFlow<IrrigationUiState> = _uiState.asStateFlow()

    private var currentJob: Job? = null
    private var lastCommand: IrrigationCommand? = null

    init {
        viewModelScope.launch {
            preferences.loadState()?.let { persistedState ->
                _uiState.value = persistedState
            }
        }
    }

    fun updateDuration(durationMinutes: Int) {
        if (_uiState.value.isBusy) return
        updateState { it.copy(selectedDurationMinutes = durationMinutes) }
    }

    fun activateIrrigation() {
        val currentState = _uiState.value
        if (currentState.remoteState == RemoteIrrigationState.ACTIVE) {
            showCommandBlockedMessage("El riego ya se encuentra activo. No es necesario reenviar el comando.")
            return
        }

        val duration = currentState.selectedDurationMinutes
        sendCommand(IrrigationCommand(IrrigationCommandType.ACTIVATE, duration))
    }

    fun stopIrrigation() {
        val currentState = _uiState.value
        if (currentState.remoteState == RemoteIrrigationState.OFF) {
            showCommandBlockedMessage("El sistema ya esta apagado. No hay riego activo para detener.")
            return
        }

        sendCommand(IrrigationCommand(IrrigationCommandType.STOP))
    }

    fun retryLastCommand() {
        val command = lastCommand ?: return
        if (_uiState.value.isBusy) return
        sendCommand(command)
    }

    private fun showCommandBlockedMessage(message: String) {
        updateState { it.copy(message = message) }
    }

    private fun sendCommand(command: IrrigationCommand) {
        if (currentJob?.isActive == true) return

        lastCommand = command
        currentJob = viewModelScope.launch {
            updateState {
                it.copy(
                    status = IrrigationStatus.SENDING_PULSE,
                    isBusy = true,
                    message = buildPulseMessage(command),
                    canRetryLastCommand = false
                )
            }

            // Keep the sending state visible in the demo.
            delay(350)

            updateState {
                it.copy(
                    status = IrrigationStatus.WAITING_CONFIRMATION,
                    message = "Esperando confirmacion del servidor IoT simulado.",
                    canRetryLastCommand = false
                )
            }

            val result = repository.sendCommand(command)
            applyServerResult(command, result)
        }
    }

    private fun applyServerResult(command: IrrigationCommand, result: IrrigationServerResult) {
        when (result) {
            is IrrigationServerResult.Success -> {
                updateState {
                    it.copy(
                        status = if (result.remoteState == RemoteIrrigationState.ACTIVE) {
                            IrrigationStatus.IRRIGATION_ACTIVE
                        } else {
                            IrrigationStatus.IRRIGATION_STOPPED
                        },
                        remoteState = result.remoteState,
                        isBusy = false,
                        message = result.message,
                        lastLatencyMs = result.latencyMs,
                        commandLogs = appendLog(it.commandLogs, command, "Exito", result.message, result.latencyMs),
                        canRetryLastCommand = false
                    )
                }
            }

            is IrrigationServerResult.Error -> {
                updateState {
                    it.copy(
                        status = IrrigationStatus.SERVER_ERROR,
                        remoteState = result.remoteState,
                        isBusy = false,
                        message = result.message,
                        lastLatencyMs = result.latencyMs,
                        commandLogs = appendLog(it.commandLogs, command, "Error", result.message, result.latencyMs),
                        canRetryLastCommand = true
                    )
                }
            }

            is IrrigationServerResult.Timeout -> {
                updateState {
                    it.copy(
                        status = IrrigationStatus.TIMEOUT,
                        remoteState = result.remoteState,
                        isBusy = false,
                        message = result.message,
                        lastLatencyMs = result.latencyMs,
                        commandLogs = appendLog(it.commandLogs, command, "Timeout", result.message, result.latencyMs),
                        canRetryLastCommand = true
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
        return listOf(CommandLogEntry(title = title, detail = detail)) + currentLogs.take(19)
    }

    private fun updateState(transform: (IrrigationUiState) -> IrrigationUiState) {
        _uiState.update(transform)
        persistCurrentState()
    }

    private fun persistCurrentState() {
        val currentState = _uiState.value.copy(canRetryLastCommand = false)
        viewModelScope.launch {
            preferences.saveState(currentState)
        }
    }

    override fun onCleared() {
        currentJob?.cancel()
        super.onCleared()
    }
}
