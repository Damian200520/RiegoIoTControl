package com.example.controladoriotderiegoadistancia

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "irrigation_prefs")

class IrrigationPreferences(private val context: Context) {

    suspend fun loadState(): IrrigationUiState? {
        val preferences = context.dataStore.data.first()
        val statusName = preferences[STATUS] ?: return null
        val remoteStateName = preferences[REMOTE_STATE] ?: return null

        val logs = preferences[COMMAND_LOGS]
            ?.split("\u001E")
            ?.mapNotNull(CommandLogEntry::decode)
            .orEmpty()

        val restoredStatus = IrrigationStatus.valueOf(statusName)
        val normalizedStatus = when (restoredStatus) {
            IrrigationStatus.SENDING_PULSE,
            IrrigationStatus.WAITING_CONFIRMATION -> IrrigationStatus.TIMEOUT

            else -> restoredStatus
        }

        val normalizedMessage = if (normalizedStatus == IrrigationStatus.TIMEOUT && preferences[MESSAGE]?.contains("Esperando confirmacion") == true) {
            "La operacion anterior fue interrumpida por el ciclo de vida de la app."
        } else {
            preferences[MESSAGE] ?: "Sistema listo para enviar comandos."
        }

        return IrrigationUiState(
            status = normalizedStatus,
            remoteState = RemoteIrrigationState.valueOf(remoteStateName),
            selectedDurationMinutes = preferences[SELECTED_DURATION] ?: 5,
            isBusy = false,
            message = normalizedMessage,
            lastLatencyMs = preferences[LAST_LATENCY],
            commandLogs = logs,
            canRetryLastCommand = false
        )
    }

    suspend fun saveState(uiState: IrrigationUiState) {
        context.dataStore.edit { preferences ->
            preferences[STATUS] = uiState.status.name
            preferences[REMOTE_STATE] = uiState.remoteState.name
            preferences[SELECTED_DURATION] = uiState.selectedDurationMinutes
            preferences[MESSAGE] = uiState.message

            uiState.lastLatencyMs?.let { preferences[LAST_LATENCY] = it } ?: preferences.remove(LAST_LATENCY)

            preferences[COMMAND_LOGS] = uiState.commandLogs.joinToString("\u001E") { it.encode() }
        }
    }

    private companion object {
        val STATUS = stringPreferencesKey("status")
        val REMOTE_STATE = stringPreferencesKey("remote_state")
        val SELECTED_DURATION = intPreferencesKey("selected_duration")
        val MESSAGE = stringPreferencesKey("message")
        val LAST_LATENCY = longPreferencesKey("last_latency")
        val COMMAND_LOGS = stringPreferencesKey("command_logs")
    }
}
