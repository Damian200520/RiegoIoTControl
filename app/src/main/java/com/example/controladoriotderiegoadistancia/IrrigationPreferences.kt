package com.example.controladoriotderiegoadistancia

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/**
 * Singleton DataStore delegate for the irrigation app preferences.
 * DataStore uses Protocol Buffers internally and performs all disk I/O on a background
 * thread managed by kotlinx.coroutines, ensuring the main thread is never blocked.
 *
 * Unlike SharedPreferences, DataStore provides:
 * - Atomic read-modify-write operations (no partial writes on crash)
 * - Type-safe key access via Preferences.Key<T>
 * - Kotlin coroutines integration (suspend functions instead of commit/apply)
 *
 * File location: /data/data/<package>/files/datastore/irrigation_prefs.preferences_pb
 */
private val Context.dataStore by preferencesDataStore(name = "irrigation_prefs")

/**
 * Handles persistence of the UI state to survive process death and app restarts.
 *
 * Why this matters for OOM Killer prevention:
 * When Android's Low Memory Killer (LMK) terminates a background process to reclaim RAM,
 * all in-memory state (ViewModel, StateFlow values) is lost. By persisting the critical
 * UI state to DataStore after every state change, we ensure that:
 * 1. The user sees their last known state when reopening the app
 * 2. In-flight operations are normalized to TIMEOUT status (they were interrupted)
 * 3. Command history is preserved for traceability
 *
 * This is especially important on low-RAM devices (1-2GB LPDDR3) where the LMK
 * is more aggressive and background apps are killed within seconds of losing focus.
 *
 * Lifecycle integration:
 * When the app transitions to BACKGROUND, the ViewModel calls [saveState] to flush
 * the current state. If the process is killed before onDestroy, the saved state
 * in DataStore serves as a crash-recovery checkpoint.
 */
class IrrigationPreferences(private val context: Context) {

    /**
     * Loads the last persisted UI state from DataStore.
     *
     * Normalization logic: If the saved status was SENDING_PULSE or WAITING_CONFIRMATION,
     * it means the app was killed mid-operation. We normalize these to TIMEOUT
     * to inform the user that the previous operation was interrupted.
     *
     * This prevents the UI from showing a stale "sending" spinner on restart,
     * which would confuse the user and block further interactions.
     *
     * @return The restored [IrrigationUiState], or null if no previous state exists
     *         (first launch of the app).
     */
    suspend fun loadState(): IrrigationUiState? {
        val preferences = context.dataStore.data.first()
        val statusName = preferences[STATUS] ?: return null
        val remoteStateName = preferences[REMOTE_STATE] ?: return null

        // Decode the serialized command log entries from the compact string format.
        val logs = preferences[COMMAND_LOGS]
            ?.split("\u001E")
            ?.mapNotNull(CommandLogEntry::decode)
            .orEmpty()

        val restoredStatus = IrrigationStatus.valueOf(statusName)

        // Normalize transient states: if the app was killed while a command was in-flight,
        // the operation is effectively lost. We report it as TIMEOUT rather than keeping
        // a misleading "sending" state that would never resolve.
        val normalizedStatus = when (restoredStatus) {
            IrrigationStatus.SENDING_PULSE,
            IrrigationStatus.WAITING_CONFIRMATION -> IrrigationStatus.TIMEOUT

            else -> restoredStatus
        }

        // Update the message if the original state was mid-operation.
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

    /**
     * Persists the current UI state to DataStore.
     *
     * The [edit] function is an atomic read-modify-write operation that uses a
     * coroutine-based transaction internally. Even if the process is killed
     * mid-write, DataStore guarantees no partial/corrupted data on disk
     * (it writes to a temporary file first, then atomically renames it).
     *
     * Performance: Each save serializes ~500 bytes of data. At our maximum
     * write frequency (one save per command, with human interaction latency),
     * this generates negligible disk I/O (< 1 KB/s), well within the NAND
     * flash write endurance limits.
     */
    suspend fun saveState(uiState: IrrigationUiState) {
        context.dataStore.edit { preferences ->
            preferences[STATUS] = uiState.status.name
            preferences[REMOTE_STATE] = uiState.remoteState.name
            preferences[SELECTED_DURATION] = uiState.selectedDurationMinutes
            preferences[MESSAGE] = uiState.message

            uiState.lastLatencyMs?.let { preferences[LAST_LATENCY] = it } ?: preferences.remove(LAST_LATENCY)

            // Serialize command logs using ASCII Record Separator (0x1E) between entries.
            preferences[COMMAND_LOGS] = uiState.commandLogs.joinToString("\u001E") { it.encode() }
        }
    }

    /**
     * DataStore preference keys. Using typed keys prevents type-mismatch errors
     * at compile time (vs. SharedPreferences where any key returns any type).
     */
    private companion object {
        val STATUS = stringPreferencesKey("status")
        val REMOTE_STATE = stringPreferencesKey("remote_state")
        val SELECTED_DURATION = intPreferencesKey("selected_duration")
        val MESSAGE = stringPreferencesKey("message")
        val LAST_LATENCY = longPreferencesKey("last_latency")
        val COMMAND_LOGS = stringPreferencesKey("command_logs")
    }
}
