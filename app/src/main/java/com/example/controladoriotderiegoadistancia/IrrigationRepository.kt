package com.example.controladoriotderiegoadistancia

class IrrigationRepository(
    private val api: FakeIrrigationApi = FakeIrrigationApi()
) {

    // This is only a demo token to simulate authentication.
    // In production, credentials must not be hardcoded in the app.
    private val apiKey = "demo-irrigation-token"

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
