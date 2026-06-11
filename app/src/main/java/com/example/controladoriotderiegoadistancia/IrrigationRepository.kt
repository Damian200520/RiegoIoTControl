package com.example.controladoriotderiegoadistancia

/**
 * Repository layer that bridges the ViewModel (app logic) with the FakeIrrigationApi (network/server layer).
 *
 * In Clean Architecture terms, this is the "Data" layer gateway. It:
 * 1. Maps domain-level [IrrigationCommand] objects to API-level [IrrigationApiRequest] DTOs
 * 2. Injects the authentication token (simulated)
 * 3. Returns a type-safe [IrrigationServerResult] to the ViewModel
 *
 * The repository is intentionally stateless — it does not cache results or hold mutable state.
 * This ensures that multiple calls from different coroutines do not create race conditions,
 * and the garbage collector can reclaim temporary objects immediately after each call.
 *
 * Threading: The suspend function [sendCommand] does not block any thread.
 * It suspends the calling coroutine while the FakeIrrigationApi simulates network latency
 * via `delay()`, freeing the thread to execute other coroutines. This is critical for
 * keeping the main thread responsive (no ANR) and reducing CPU utilization (less thermal load).
 *
 * Security note: In production, the [apiKey] must be retrieved from Android Keystore
 * (hardware-backed secure storage) or fetched from a secure token endpoint via OAuth 2.0.
 * Hardcoding credentials in source code is a critical vulnerability (CWE-798).
 */
class IrrigationRepository(
    private val api: FakeIrrigationApi = FakeIrrigationApi()
) {

    // This is only a demo token to simulate authentication.
    // In production, credentials must not be hardcoded in the app.
    // They should be stored in Android Keystore (TEE-backed on supported SoCs)
    // or retrieved via a secure OAuth 2.0 token exchange with the backend.
    private val apiKey = "demo-irrigation-token"

    /**
     * Sends an irrigation command to the remote IoT server.
     *
     * This is a suspend function that runs on the caller's coroutine dispatcher.
     * The ViewModel launches it from [viewModelScope], which uses Dispatchers.Main.immediate.
     * Since the underlying API call only uses `delay()` (non-blocking), this is safe on Main.
     * In a production app with real HTTP calls (OkHttp/Retrofit), you would switch to
     * Dispatchers.IO to avoid blocking the UI thread.
     *
     * @param command The domain-level command to execute.
     * @return A type-safe [IrrigationServerResult] representing success, error, or timeout.
     */
    suspend fun sendCommand(command: IrrigationCommand): IrrigationServerResult {
        return api.dispatch(
            IrrigationApiRequest(
                command = command.type.name,
                durationMinutes = command.durationMinutes,
                token = apiKey
            )
        )
    }
}
