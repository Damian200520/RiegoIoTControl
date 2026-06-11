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

/**
 * Central ViewModel for the IoT Irrigation Controller application.
 *
 * Architecture role: Acts as the "brain" between the UI layer (Jetpack Compose) and the
 * data layer (Repository -> FakeIrrigationApi). Follows the MVVM pattern with Unidirectional
 * Data Flow (UDF): UI events flow DOWN as function calls, UI state flows UP as StateFlow emissions.
 *
 * Why AndroidViewModel instead of ViewModel:
 * We extend [AndroidViewModel] to access the Application context, which is needed for:
 * 1. DataStore persistence (IrrigationPreferences)
 * 2. Haptic feedback (Vibrator system service)
 * 3. Network connectivity monitoring (ConnectivityManager system service)
 * Using Application context (not Activity context) prevents memory leaks because
 * the Application outlives any individual Activity instance.
 *
 * Coroutine lifecycle management:
 * All coroutines are launched in [viewModelScope], which is tied to the ViewModel's lifecycle.
 * When the ViewModel is cleared (Activity is finished and not recreating), viewModelScope
 * is automatically cancelled, which:
 * - Cancels all in-flight network requests (cooperative cancellation via delay/yield)
 * - Releases coroutine-held references, allowing garbage collection
 * - Prevents the OOM Killer from targeting the app due to leaked coroutines
 *
 * Hardware integration:
 * - [hapticHelper]: Interfaces with the vibration motor (LRA/ERM) via Android Vibrator HAL
 * - [connectivityObserver]: Monitors network state via ConnectivityManager OS callbacks
 * - [lifecycleObserver]: Tracks foreground/background transitions for resource management
 *
 * big.LITTLE scheduling implications:
 * Kotlin coroutines with Dispatchers.Main.immediate use the UI thread, which the Android
 * scheduler keeps on a "big" core (Cortex-A7x) for responsiveness. The suspend points
 * (delay, withTimeoutOrNull) yield the thread, allowing the scheduler to migrate the
 * thread to a "LITTLE" core (Cortex-A5x) during idle periods, reducing power consumption.
 */
class IrrigationViewModel(application: Application) : AndroidViewModel(application) {

    // Data layer: Repository provides a clean interface to the simulated IoT server.
    private val repository = IrrigationRepository()

    // Persistence layer: Saves UI state to DataStore for process death recovery.
    private val preferences = IrrigationPreferences(application.applicationContext)

    // Hardware layer: Provides tactile feedback through the device's vibration motor.
    // Instantiated with Application context to avoid Activity lifecycle coupling.
    val hapticHelper = HapticFeedbackHelper(application.applicationContext)

    // OS integration layer: Monitors real-time network connectivity changes
    // via the Android ConnectivityManager system service.
    val connectivityObserver = ConnectivityObserver(application.applicationContext)

    // Lifecycle tracking: Observes Activity foreground/background transitions
    // to proactively manage resources and prevent OOM termination.
    val lifecycleObserver = AppLifecycleObserver()

    // Primary UI state holder. MutableStateFlow provides:
    // - Thread-safe atomic updates (compare-and-set under the hood)
    // - Conflation: only the latest state is delivered to collectors
    // - Equality-based emission filtering: no recomposition if state hasn't changed
    private val _uiState = MutableStateFlow(IrrigationUiState())
    val uiState: StateFlow<IrrigationUiState> = _uiState.asStateFlow()

    // Reference to the currently executing command coroutine.
    // Used to prevent duplicate commands and for cancellation on ViewModel.onCleared().
    private var currentJob: Job? = null

    // Stores the last attempted command for retry functionality.
    // Nullable to indicate "no command has been sent yet".
    private var lastCommand: IrrigationCommand? = null

    init {
        // Restore persisted state from DataStore on ViewModel creation.
        // This runs asynchronously to avoid blocking the main thread during Activity.onCreate().
        viewModelScope.launch {
            preferences.loadState()?.let { persistedState ->
                _uiState.value = persistedState
            }
        }

        // Collect network connectivity status changes and reflect them in the UI state.
        // When network is lost, buttons are disabled to prevent pointless I/O operations
        // that would waste CPU cycles, wake up the cellular radio, and contribute to
        // thermal throttling without any possibility of success.
        viewModelScope.launch {
            connectivityObserver.networkStatus.collect { networkStatus ->
                val isAvailable = networkStatus == NetworkStatus.AVAILABLE
                updateState { it.copy(networkAvailable = isAvailable) }
            }
        }

        // Collect lifecycle state changes (foreground/background transitions).
        // When the app goes to background:
        // 1. Cancel any in-flight command to free coroutine memory
        // 2. Unregister the network callback to release system resources
        // 3. Persist the current state as a checkpoint
        // When the app returns to foreground:
        // 1. Re-register the network callback
        // This proactive resource management reduces the app's PSS memory footprint,
        // lowering the oom_adj_score and making it less likely to be killed by the LMK.
        viewModelScope.launch {
            lifecycleObserver.state.collect { lifecycle ->
                updateState { it.copy(lifecycleState = lifecycle) }
                when (lifecycle) {
                    AppLifecycleState.FOREGROUND -> {
                        connectivityObserver.start()
                    }
                    AppLifecycleState.BACKGROUND -> {
                        // Cancel in-flight commands: the user cannot see the result anyway,
                        // and holding the coroutine alive increases memory pressure.
                        if (currentJob?.isActive == true) {
                            currentJob?.cancel()
                            updateState {
                                it.copy(
                                    status = IrrigationStatus.TIMEOUT,
                                    isBusy = false,
                                    message = "Operacion cancelada: la app paso a segundo plano.",
                                    canRetryLastCommand = true
                                )
                            }
                        }
                        // Unregister network callback to release binder references.
                        connectivityObserver.stop()
                        // Flush state to DataStore in case the OOM Killer terminates the process.
                        persistCurrentState()
                    }
                }
            }
        }
    }

    /**
     * Updates the selected irrigation duration.
     * Blocked while a command is in-flight to prevent configuration changes mid-operation.
     */
    fun updateDuration(durationMinutes: Int) {
        if (_uiState.value.isBusy) return
        updateState { it.copy(selectedDurationMinutes = durationMinutes) }
    }

    /**
     * Initiates an irrigation activation command.
     *
     * Guards against duplicate activation: if the remote state is already ACTIVE,
     * the command is rejected locally without generating network I/O.
     * This prevents unnecessary radio wake-ups and server load.
     */
    fun activateIrrigation() {
        val currentState = _uiState.value
        if (currentState.remoteState == RemoteIrrigationState.ACTIVE) {
            showCommandBlockedMessage("El riego ya se encuentra activo. No es necesario reenviar el comando.")
            return
        }

        val duration = currentState.selectedDurationMinutes
        sendCommand(IrrigationCommand(IrrigationCommandType.ACTIVATE, duration))
    }

    /**
     * Initiates an irrigation stop command.
     *
     * Guards against duplicate stop: if the remote state is already OFF,
     * the command is rejected locally.
     */
    fun stopIrrigation() {
        val currentState = _uiState.value
        if (currentState.remoteState == RemoteIrrigationState.OFF) {
            showCommandBlockedMessage("El sistema ya esta apagado. No hay riego activo para detener.")
            return
        }

        sendCommand(IrrigationCommand(IrrigationCommandType.STOP))
    }

    /**
     * Retries the last failed or timed-out command.
     * Only available when [canRetryLastCommand] is true in the UI state.
     */
    fun retryLastCommand() {
        val command = lastCommand ?: return
        if (_uiState.value.isBusy) return
        sendCommand(command)
    }

    /**
     * Displays a message without sending a command (for blocked actions).
     */
    private fun showCommandBlockedMessage(message: String) {
        updateState { it.copy(message = message) }
    }

    /**
     * Core command execution flow.
     *
     * This method orchestrates the full asynchronous command lifecycle:
     * 1. SENDING_PULSE: UI shows "sending" state + haptic click feedback
     * 2. WAITING_CONFIRMATION: UI shows "waiting" state with progress indicator
     * 3. Result handling: Success (haptic success) / Error (haptic error) / Timeout (haptic error)
     *
     * The entire flow runs in a single coroutine launched in [viewModelScope].
     * If the Activity is destroyed during execution, viewModelScope cancellation
     * will interrupt the delay() calls at the next suspension point, preventing
     * the coroutine from holding references to destroyed Activity objects (memory leak).
     *
     * Thread safety: Only one command can execute at a time (guarded by [currentJob]).
     * This prevents race conditions on [_uiState] and duplicate server requests.
     */
    private fun sendCommand(command: IrrigationCommand) {
        // Prevent duplicate concurrent commands.
        if (currentJob?.isActive == true) return

        lastCommand = command

        // Launch the command in viewModelScope for automatic lifecycle cancellation.
        // viewModelScope uses Dispatchers.Main.immediate, meaning the coroutine starts
        // synchronously on the calling thread (the UI thread) until the first suspension point.
        currentJob = viewModelScope.launch {
            // Phase 1: SENDING_PULSE — UI feedback that the command is being transmitted.
            // Trigger haptic click to physically confirm the button press to the user.
            hapticHelper.confirmClick()

            updateState {
                it.copy(
                    status = IrrigationStatus.SENDING_PULSE,
                    isBusy = true,
                    message = buildPulseMessage(command),
                    canRetryLastCommand = false
                )
            }

            // Brief delay to keep the "sending" state visible in the UI.
            // This is a UX decision, not a technical requirement.
            // delay() suspends the coroutine without blocking the thread.
            delay(350)

            // Phase 2: WAITING_CONFIRMATION — the command has been "sent", awaiting server response.
            updateState {
                it.copy(
                    status = IrrigationStatus.WAITING_CONFIRMATION,
                    message = "Esperando confirmacion del servidor IoT simulado.",
                    canRetryLastCommand = false
                )
            }

            // Phase 3: Execute the network request via the Repository.
            // This suspend call will take 1-8 seconds depending on the simulated scenario.
            val result = repository.sendCommand(command)

            // Phase 4: Apply the server result to the UI state and trigger haptic feedback.
            applyServerResult(command, result)
        }
    }

    /**
     * Maps the server result to UI state updates and triggers appropriate haptic feedback.
     *
     * Haptic feedback provides a physical confirmation channel that works even when
     * the user is not looking at the screen (e.g., phone in pocket while in the field).
     * This is critical for IoT control apps where the user may walk away after pressing a button.
     */
    private fun applyServerResult(command: IrrigationCommand, result: IrrigationServerResult) {
        when (result) {
            is IrrigationServerResult.Success -> {
                // Double-pulse haptic pattern to confirm successful command execution.
                hapticHelper.confirmSuccess()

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
                // Strong single-pulse haptic to alert the user of failure.
                hapticHelper.notifyError()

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
                // Strong single-pulse haptic to alert the user of timeout.
                hapticHelper.notifyError()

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

    /**
     * Builds a descriptive message for the SENDING_PULSE phase.
     */
    private fun buildPulseMessage(command: IrrigationCommand): String = when (command.type) {
        IrrigationCommandType.ACTIVATE -> "Enviando pulso logico para activar riego ${command.durationMinutes} minutos."
        IrrigationCommandType.STOP -> "Enviando pulso logico para detener el riego."
    }

    /**
     * Appends a new log entry to the command history, maintaining a maximum of 20 entries.
     *
     * The list is capped at 20 entries to prevent unbounded memory growth.
     * On a device with 2GB LPDDR4 RAM, each CommandLogEntry occupies ~200 bytes on the heap
     * (including String backing arrays). 20 entries = ~4KB, which is negligible.
     * Without this cap, a user repeatedly pressing buttons could grow the list indefinitely,
     * eventually causing an OutOfMemoryError and OOM Killer termination.
     *
     * Prepending (newest first) is an O(n) operation on Kotlin's immutable list,
     * but with n capped at 20, this is effectively O(1) in practice.
     */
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

    /**
     * Applies a state transformation and persists the result to DataStore.
     *
     * The [update] function on MutableStateFlow is an atomic compare-and-set operation,
     * ensuring thread safety even if called from different coroutines.
     * After each state change, we persist to DataStore as an OOM recovery checkpoint.
     */
    private fun updateState(transform: (IrrigationUiState) -> IrrigationUiState) {
        _uiState.update(transform)
        persistCurrentState()
    }

    /**
     * Persists the current UI state to DataStore asynchronously.
     * The retry flag is cleared before persistence to avoid restoring a stale retry prompt.
     */
    private fun persistCurrentState() {
        val currentState = _uiState.value.copy(canRetryLastCommand = false)
        viewModelScope.launch {
            preferences.saveState(currentState)
        }
    }

    /**
     * Called by the Android framework when the ViewModel is being destroyed.
     *
     * This is the last chance to release resources before the garbage collector
     * reclaims this object. We cancel any in-flight command coroutine to:
     * 1. Release coroutine-held references (prevents memory leaks)
     * 2. Stop the network callback (prevents binder thread leaks)
     * 3. Allow the GC to collect the ViewModel and its dependencies
     *
     * Note: viewModelScope.cancel() is called automatically by the framework AFTER
     * onCleared(), but we cancel [currentJob] explicitly for immediate resource release.
     */
    override fun onCleared() {
        currentJob?.cancel()
        connectivityObserver.stop()
        super.onCleared()
    }
}
