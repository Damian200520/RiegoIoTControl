package com.example.controladoriotderiegoadistancia

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Represents the application's position within the Android Activity lifecycle.
 *
 * Android OS lifecycle states and their hardware implications:
 *
 * FOREGROUND: The Activity is visible and interactive. The OS allocates a higher
 *   CPU scheduling priority (CFS nice value) and GPU rendering resources.
 *   The app is unlikely to be targeted by the OOM Killer (oom_adj_score is low).
 *
 * BACKGROUND: The Activity is no longer visible. The OS may:
 *   - Reduce CPU frequency for this process (big.LITTLE scheduler moves it to LITTLE cores)
 *   - Restrict network access (App Standby Buckets on Android 9+)
 *   - Increase the oom_adj_score, making it a candidate for the OOM Killer
 *   - Apply thermal mitigation policies that throttle background processes first
 *
 * By tracking these transitions, the app can proactively release resources (cancel jobs,
 * unregister sensor callbacks, flush caches) before the OS forcefully reclaims them.
 */
enum class AppLifecycleState {
    FOREGROUND,
    BACKGROUND
}

/**
 * Observes the Activity lifecycle to detect foreground/background transitions.
 *
 * This observer is registered on the Activity's lifecycle (not ProcessLifecycleOwner)
 * to get precise per-activity state tracking.
 *
 * OOM Killer prevention strategy:
 * When the app enters BACKGROUND, the ViewModel should:
 * 1. Cancel any pending network coroutines to free heap memory
 * 2. Persist critical state to DataStore (non-volatile storage)
 * 3. Unregister system callbacks (ConnectivityManager, SensorManager)
 *
 * This reduces the app's PSS (Proportional Set Size) memory footprint,
 * lowering the oom_adj_score and making it less likely to be killed.
 *
 * Thermal throttling mitigation:
 * Background apps that continue heavy processing contribute to SoC temperature.
 * By pausing work in BACKGROUND, we reduce thermal pressure on the
 * big cores (Cortex-A7x/X series), allowing the OS thermal governor
 * to keep clock speeds higher for foreground apps.
 */
class AppLifecycleObserver : DefaultLifecycleObserver {

    private val _state = MutableStateFlow(AppLifecycleState.FOREGROUND)

    /** Exposes the current lifecycle state as an observable flow. */
    val state: StateFlow<AppLifecycleState> = _state.asStateFlow()

    /**
     * Called when the Activity becomes visible (onStart).
     * At this point the OS has allocated a rendering surface and the app
     * is in the "started" state with a low oom_adj_score.
     */
    override fun onStart(owner: LifecycleOwner) {
        _state.value = AppLifecycleState.FOREGROUND
    }

    /**
     * Called when the Activity is no longer visible (onStop).
     * The OS may now reclaim rendering surfaces and move the process
     * to a lower priority scheduling group. This is where we must
     * release all non-essential resources to avoid OOM termination.
     */
    override fun onStop(owner: LifecycleOwner) {
        _state.value = AppLifecycleState.BACKGROUND
    }
}
