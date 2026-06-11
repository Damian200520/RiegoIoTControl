package com.example.controladoriotderiegoadistancia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.controladoriotderiegoadistancia.ui.theme.ControladorIoTDeRiegoADistanciaTheme
import com.example.controladoriotderiegoadistancia.ui.theme.StatusActive
import com.example.controladoriotderiegoadistancia.ui.theme.StatusError
import com.example.controladoriotderiegoadistancia.ui.theme.StatusStopped
import com.example.controladoriotderiegoadistancia.ui.theme.StatusWarning

/**
 * Navigation sections for the bottom navigation bar.
 * Each section maps to a distinct screen in the single-Activity architecture.
 */
private enum class AppSection(val label: String, val icon: ImageVector) {
    CONTROL("Control", Icons.Filled.Home),
    ACTIVITY("Actividad", Icons.Filled.QueryStats),
    ABOUT("Acerca de", Icons.Filled.Info)
}

/**
 * Main entry point of the application.
 *
 * This Activity follows the single-Activity architecture pattern recommended by Google.
 * All screen navigation is handled via Compose state (selectedSection), not by launching
 * new Activities. This is more memory-efficient because:
 * - Only one Activity object exists on the back stack
 * - No IPC (Inter-Process Communication) overhead for Activity transitions
 * - The OS can reclaim memory from a single process instead of multiple Activity tasks
 *
 * Lifecycle management:
 * The Activity registers the ViewModel's lifecycle observer in onCreate() to track
 * foreground/background transitions. This enables the ViewModel to proactively:
 * - Cancel in-flight network requests when going to background (saves CPU and radio power)
 * - Unregister system callbacks (ConnectivityManager) to release binder references
 * - Persist state to DataStore before potential OOM Killer termination
 * - Re-register callbacks when returning to foreground
 *
 * Hardware integration registration:
 * - ConnectivityObserver: Started in onStart(), stopped by the ViewModel when lifecycle changes
 * - HapticFeedbackHelper: Initialized once, uses Application context (no leak risk)
 * - AppLifecycleObserver: Registered on this Activity's lifecycle for precise tracking
 */
@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {

    // ViewModel is scoped to this Activity's lifecycle via the viewModels() delegate.
    // It survives configuration changes (rotation, language change) without re-creation.
    private val viewModel: IrrigationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Register the lifecycle observer to track foreground/background transitions.
        // The observer's callbacks (onStart, onStop) will update a StateFlow in the ViewModel,
        // which triggers resource management logic (cancel jobs, unregister callbacks, persist state).
        lifecycle.addObserver(viewModel.lifecycleObserver)

        // Start monitoring network connectivity via the OS ConnectivityManager.
        // This registers a NetworkCallback that receives events on a system binder thread.
        viewModel.connectivityObserver.start()

        // Enable edge-to-edge rendering for modern Android UI (draws behind system bars).
        enableEdgeToEdge()

        setContent {
            ControladorIoTDeRiegoADistanciaTheme {
                // collectAsStateWithLifecycle() is lifecycle-aware: it automatically stops
                // collecting when the Activity is in STOPPED state, preventing unnecessary
                // recompositions when the UI is not visible. This reduces CPU usage in
                // background, contributing to thermal throttling mitigation.
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                var selectedSection by rememberSaveable { mutableStateOf(AppSection.CONTROL) }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text("Riego IoT Control", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = when (selectedSection) {
                                            AppSection.CONTROL -> "Panel operativo del sistema de riego"
                                            AppSection.ACTIVITY -> "Historial, metricas y trazabilidad"
                                            AppSection.ABOUT -> "Arquitectura, seguridad y alcance academico"
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            AppSection.entries.forEach { section ->
                                NavigationBarItem(
                                    selected = selectedSection == section,
                                    onClick = { selectedSection = section },
                                    icon = { Icon(section.icon, contentDescription = section.label) },
                                    label = { Text(section.label) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    IrrigationAppContent(
                        uiState = uiState,
                        selectedSection = selectedSection,
                        onDurationSelected = viewModel::updateDuration,
                        onActivateClick = viewModel::activateIrrigation,
                        onStopClick = viewModel::stopIrrigation,
                        onRetryClick = viewModel::retryLastCommand,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: App Content Router
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Routes to the appropriate screen based on the selected navigation section.
 * Uses a `when` expression for exhaustive matching — the Kotlin compiler
 * enforces that all enum values are handled, preventing runtime crashes.
 */
@Composable
private fun IrrigationAppContent(
    uiState: IrrigationUiState,
    selectedSection: AppSection,
    onDurationSelected: (Int) -> Unit,
    onActivateClick: () -> Unit,
    onStopClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (selectedSection) {
        AppSection.CONTROL -> ControlScreen(
            uiState = uiState,
            onDurationSelected = onDurationSelected,
            onActivateClick = onActivateClick,
            onStopClick = onStopClick,
            onRetryClick = onRetryClick,
            modifier = modifier
        )

        AppSection.ACTIVITY -> ActivityScreen(uiState = uiState, modifier = modifier)
        AppSection.ABOUT -> AboutScreen(modifier = modifier)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Control Screen
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Primary control screen showing system status, action buttons, and technical metrics.
 * Includes a network connectivity banner and lifecycle state indicator.
 */
@Composable
private fun ControlScreen(
    uiState: IrrigationUiState,
    onDurationSelected: (Int) -> Unit,
    onActivateClick: () -> Unit,
    onStopClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stats = rememberStats(uiState.commandLogs)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Network connectivity banner — visible when there is no active internet connection.
        // This gives the user immediate visual feedback about why actions are disabled,
        // correlating the OS network state with the app's operational capability.
        if (!uiState.networkAvailable) {
            NetworkBanner()
        }

        HeroCard(uiState = uiState)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallMetricCard(
                modifier = Modifier.weight(1f),
                title = "Exitos",
                value = stats.successCount.toString(),
                icon = Icons.Filled.CheckCircle,
                accent = StatusActive
            )
            SmallMetricCard(
                modifier = Modifier.weight(1f),
                title = "Errores",
                value = stats.errorCount.toString(),
                icon = Icons.Filled.SyncProblem,
                accent = StatusError
            )
            SmallMetricCard(
                modifier = Modifier.weight(1f),
                title = "Timeouts",
                value = stats.timeoutCount.toString(),
                icon = Icons.Filled.TimerOff,
                accent = StatusWarning
            )
        }

        StatusOverviewCard(uiState = uiState)
        ActionCard(uiState = uiState, onDurationSelected = onDurationSelected, onActivateClick = onActivateClick, onStopClick = onStopClick)

        if (uiState.canRetryLastCommand) {
            RetryCard(uiState = uiState, onRetryClick = onRetryClick)
        }

        if (uiState.isBusy) {
            WaitingCard()
        }

        TechnicalSummaryCard(uiState = uiState)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Activity Screen
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Activity screen showing command history, performance metrics, and traceability data.
 */
@Composable
private fun ActivityScreen(uiState: IrrigationUiState, modifier: Modifier = Modifier) {
    val stats = rememberStats(uiState.commandLogs)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionHeader(
            title = "Actividad operativa",
            subtitle = "Panel de trazabilidad de comandos y comportamiento del backend simulado."
        )

        ElevatedCardContainer {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Resumen de ejecucion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SmallMetricCard(
                        modifier = Modifier.weight(1f),
                        title = "Comandos",
                        value = stats.totalCommands.toString(),
                        icon = Icons.Filled.History,
                        accent = MaterialTheme.colorScheme.primary
                    )
                    SmallMetricCard(
                        modifier = Modifier.weight(1f),
                        title = "Latencia media",
                        value = stats.averageLatencyText,
                        icon = Icons.Filled.Schedule,
                        accent = MaterialTheme.colorScheme.tertiary
                    )
                }
                PerformanceBar(
                    title = "Tasa de exito",
                    value = stats.successRatio,
                    accent = StatusActive,
                    label = stats.successRatioLabel
                )
                PerformanceBar(
                    title = "Tasa de fallos",
                    value = stats.failureRatio,
                    accent = StatusWarning,
                    label = stats.failureRatioLabel
                )
            }
        }

        CommandHistoryCard(logs = uiState.commandLogs)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: About Screen
// ─────────────────────────────────────────────────────────────────────────────

/**
 * About screen detailing the system architecture, security model, and hardware integration.
 */
@Composable
private fun AboutScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionHeader(
            title = "Acerca del prototipo",
            subtitle = "Arquitectura, seguridad y alcance funcional del sistema."
        )

        InfoCard(
            icon = Icons.Filled.Sensors,
            title = "Arquitectura",
            body = "Usuario -> UI Jetpack Compose -> ViewModel -> Repository -> FakeIrrigationApi -> Confirmacion asincrona -> StateFlow -> UI actualizada."
        )
        InfoCard(
            icon = Icons.Filled.Bolt,
            title = "Cloud-first",
            body = "La app representa el cliente movil. En una version real, los comandos viajarian por API REST/HTTPS hacia un backend cloud que controlaria un dispositivo IoT fisico y una electrovalvula."
        )
        InfoCard(
            icon = Icons.Filled.Vibration,
            title = "Sensores de hardware",
            body = "La app integra el motor de vibracion (Vibrator HAL) para feedback hàptico, el ConnectivityManager para monitoreo de red en tiempo real, y el LifecycleObserver del OS para gestión proactiva de recursos en foreground/background."
        )
        InfoCard(
            icon = Icons.Filled.TimerOff,
            title = "Rendimiento movil",
            body = "El prototipo es ligero para celulares Android de gama media: usa corrutinas para no bloquear el Main Thread, mantiene poca RAM ocupada (logs limitados a 20 entradas), cancela jobs en background para evitar el OOM Killer, y libera callbacks de sistema al salir a segundo plano para mitigar el Thermal Throttling."
        )
        InfoCard(
            icon = Icons.Filled.Wifi,
            title = "Conectividad inteligente",
            body = "La app monitorea el estado de red mediante ConnectivityManager. Cuando no hay conexion a internet, los botones de accion se deshabilitan automaticamente, evitando operaciones I/O inutiles que desperdiciarìan energia del radio celular y contribuirìan al calentamiento del SoC."
        )
        InfoCard(
            icon = Icons.Filled.Info,
            title = "Seguridad y alcance",
            body = "Se simula un token en la capa de datos. En produccion se requeririan HTTPS con TLS 1.3, autenticacion OAuth 2.0, tokens almacenados en Android Keystore (respaldado por TEE del SoC), validacion de comandos y confirmacion real desde backend. La app no necesita permisos invasivos y aprovecha el sandboxing de Android."
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Network Connectivity Banner
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Banner displayed when the device has no active internet connection.
 *
 * This component directly reflects the state reported by the OS ConnectivityManager
 * via the [ConnectivityObserver]. It provides:
 * 1. Visual feedback: Red-tinted card with wifi-off icon
 * 2. Functional impact: The user understands why action buttons are disabled
 * 3. Hardware transparency: Shows the OS-level network state, not just app-level assumptions
 */
@Composable
private fun NetworkBanner() {
    // Animated color transition for a smooth appearance when connectivity changes.
    val bannerColor by animateColorAsState(
        targetValue = StatusError.copy(alpha = 0.12f),
        animationSpec = tween(durationMillis = 400),
        label = "networkBannerColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bannerColor)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Filled.SignalWifiOff,
                contentDescription = "Sin conexion a internet",
                tint = StatusError
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Sin conexion a internet",
                    fontWeight = FontWeight.Bold,
                    color = StatusError
                )
                Text(
                    "Los comandos estan deshabilitados hasta que se restablezca la red.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Hero Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun HeroCard(uiState: IrrigationUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Sistema de riego remoto",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                text = uiState.status.label,
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = uiState.statusSupportText,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(text = uiState.remoteStateLabel, color = MaterialTheme.colorScheme.onPrimary, filled = false)
                StatusPill(text = "${uiState.selectedDurationMinutes} min", color = MaterialTheme.colorScheme.onPrimary, filled = false)
                // Network status pill — shows real-time connectivity from ConnectivityManager.
                StatusPill(
                    text = uiState.networkStatusLabel,
                    color = if (uiState.networkAvailable) MaterialTheme.colorScheme.onPrimary else StatusWarning,
                    filled = false
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Status Overview Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun StatusOverviewCard(uiState: IrrigationUiState) {
    ElevatedCardContainer {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Estado actual", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            StatusBadge(status = uiState.status)
            MetricRow(label = "Servidor simulado", value = "Operativo")
            MetricRow(label = "Estado remoto", value = uiState.remoteStateLabel)
            MetricRow(label = "Conectividad", value = uiState.networkStatusLabel)
            MetricRow(
                label = "Ciclo de vida",
                value = if (uiState.lifecycleState == AppLifecycleState.FOREGROUND) "Foreground (activo)" else "Background (suspendido)"
            )
            MetricRow(label = "Ultima respuesta", value = uiState.message)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Action Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ActionCard(
    uiState: IrrigationUiState,
    onDurationSelected: (Int) -> Unit,
    onActivateClick: () -> Unit,
    onStopClick: () -> Unit
) {
    ElevatedCardContainer {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Comandos operativos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { duration ->
                    FilterChip(
                        selected = duration == uiState.selectedDurationMinutes,
                        onClick = { onDurationSelected(duration) },
                        label = { Text("$duration min") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onActivateClick,
                    modifier = Modifier.weight(1f),
                    enabled = uiState.canActivate,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(" Activar")
                }
                OutlinedButton(
                    onClick = onStopClick,
                    modifier = Modifier.weight(1f),
                    enabled = uiState.canStop,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null)
                    Text(" Detener")
                }
            }

            // Dynamic help text that adapts based on both command state and network availability.
            Text(
                text = when {
                    !uiState.networkAvailable -> "Acciones deshabilitadas: sin conexion a internet. El radio celular/Wi-Fi no detecta red activa."
                    uiState.canActivate || uiState.canStop -> "Acciones disponibles segun el estado remoto confirmado."
                    else -> "Las acciones se habilitaran cuando el sistema cambie de estado o finalice la espera."
                },
                color = if (!uiState.networkAvailable) StatusWarning else MaterialTheme.colorScheme.primary
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Waiting Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun WaitingCard() {
    ElevatedCardContainer {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Esperando confirmacion", fontWeight = FontWeight.SemiBold)
                Text("La app sigue reactiva mientras el backend simulado procesa el pulso logico.")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Retry Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun RetryCard(uiState: IrrigationUiState, onRetryClick: () -> Unit) {
    val accentColor = statusColor(uiState.status)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.10f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Operacion interrumpida", fontWeight = FontWeight.Bold, color = accentColor)
            Text(uiState.statusSupportText)
            FilledTonalButton(onClick = onRetryClick, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.Bolt, contentDescription = null)
                Text(" Reintentar ultimo comando")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Technical Summary Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TechnicalSummaryCard(uiState: IrrigationUiState) {
    ElevatedCardContainer {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.QueryStats, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Resumen tecnico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            MetricRow(label = "Latencia simulada", value = uiState.lastLatencyText)
            MetricRow(label = "Estado remoto", value = uiState.remoteStateLabel)
            MetricRow(label = "Conectividad de red", value = uiState.networkStatusLabel)
            MetricRow(
                label = "Estado del proceso",
                value = if (uiState.lifecycleState == AppLifecycleState.FOREGROUND) "Foreground" else "Background"
            )
            MetricRow(label = "Ultimo mensaje", value = uiState.message)
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Text(uiState.statusSupportText, color = statusColor(uiState.status))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Command History Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CommandHistoryCard(logs: List<CommandLogEntry>) {
    ElevatedCardContainer {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Historial de comandos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            if (logs.isEmpty()) {
                EmptyStateCard()
            } else {
                logs.forEach { entry ->
                    val accent = logAccent(entry)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        tonalElevation = 1.dp,
                        shape = RoundedCornerShape(18.dp),
                        color = accent.copy(alpha = 0.10f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(accent, CircleShape)
                                )
                                Text(entry.title, fontWeight = FontWeight.Bold)
                            }
                            Text(entry.detail)
                            Text(
                                entry.timestampLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Empty State Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EmptyStateCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Aun no hay eventos registrados.", fontWeight = FontWeight.SemiBold)
            Text(
                text = "Ejecuta un comando para comenzar la trazabilidad operativa.",
                textAlign = TextAlign.Center
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Reusable UI Components
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SmallMetricCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent)
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun PerformanceBar(title: String, value: Float, accent: Color, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(label, color = accent)
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(value)
                        .fillMaxSize()
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun InfoCard(icon: ImageVector, title: String, body: String) {
    ElevatedCardContainer {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(body)
            }
        }
    }
}

@Composable
private fun StatusBadge(status: IrrigationStatus) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .background(statusColor(status).copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Surface(
            modifier = Modifier.size(10.dp),
            shape = CircleShape,
            color = statusColor(status)
        ) {}
        Text(status.label, color = statusColor(status), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatusPill(text: String, color: Color, filled: Boolean) {
    val background = if (filled) color else Color.White.copy(alpha = 0.12f)
    val foreground = if (filled) Color.White else color

    Surface(color = background, shape = RoundedCornerShape(50)) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = foreground,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ElevatedCardContainer(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        content()
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Statistics Computation
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Data class holding computed statistics derived from the command log entries.
 * Computed once per recomposition using [rememberStats] to avoid redundant calculations.
 */
private data class IrrigationStats(
    val totalCommands: Int,
    val successCount: Int,
    val errorCount: Int,
    val timeoutCount: Int,
    val averageLatencyText: String,
    val successRatio: Float,
    val failureRatio: Float
) {
    val successRatioLabel: String
        get() = "${(successRatio * 100).toInt()}%"

    val failureRatioLabel: String
        get() = "${(failureRatio * 100).toInt()}%"
}

/**
 * Computes aggregate statistics from the command log entries.
 * This is a pure function with no side effects, making it safe to call
 * during Compose recomposition without triggering additional state changes.
 */
@Composable
private fun rememberStats(logs: List<CommandLogEntry>): IrrigationStats {
    val total = logs.size
    val successes = logs.count { it.detail.startsWith("Exito") }
    val errors = logs.count { it.detail.startsWith("Error") }
    val timeouts = logs.count { it.detail.startsWith("Timeout") }
    val latencies = logs.mapNotNull { extractLatency(it.detail) }
    val averageLatency = if (latencies.isNotEmpty()) latencies.average().toLong() else null
    val failures = errors + timeouts

    return IrrigationStats(
        totalCommands = total,
        successCount = successes,
        errorCount = errors,
        timeoutCount = timeouts,
        averageLatencyText = averageLatency?.let { "$it ms" } ?: "Sin datos",
        successRatio = if (total > 0) successes.toFloat() / total else 0f,
        failureRatio = if (total > 0) failures.toFloat() / total else 0f
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Utility Functions
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Extracts the latency value (in milliseconds) from a log detail string.
 * Returns null if the latency marker is not found (graceful degradation).
 */
private fun extractLatency(detail: String): Long? {
    val marker = "Latencia: "
    val start = detail.indexOf(marker)
    if (start == -1) return null
    val value = detail.substring(start + marker.length).substringBefore(" ms")
    return value.toLongOrNull()
}

/**
 * Determines the accent color for a command log entry based on its outcome.
 */
private fun logAccent(entry: CommandLogEntry): Color = when {
    entry.detail.startsWith("Exito") -> StatusActive
    entry.detail.startsWith("Timeout") -> StatusWarning
    else -> StatusError
}

/**
 * Maps an [IrrigationStatus] to its corresponding display color.
 * Uses the Material Design color scheme for contextual consistency.
 */
@Composable
private fun statusColor(status: IrrigationStatus): Color = when (status) {
    IrrigationStatus.OFF -> MaterialTheme.colorScheme.onSurface
    IrrigationStatus.SENDING_PULSE -> MaterialTheme.colorScheme.primary
    IrrigationStatus.WAITING_CONFIRMATION -> MaterialTheme.colorScheme.tertiary
    IrrigationStatus.IRRIGATION_ACTIVE -> StatusActive
    IrrigationStatus.IRRIGATION_STOPPED -> StatusStopped
    IrrigationStatus.SERVER_ERROR -> StatusError
    IrrigationStatus.TIMEOUT -> StatusWarning
}

// ─────────────────────────────────────────────────────────────────────────────
// Section: Preview
// ─────────────────────────────────────────────────────────────────────────────

@Preview(showBackground = true)
@Composable
private fun IrrigationScreenPreview() {
    ControladorIoTDeRiegoADistanciaTheme {
        IrrigationAppContent(
            uiState = IrrigationUiState(),
            selectedSection = AppSection.CONTROL,
            onDurationSelected = {},
            onActivateClick = {},
            onStopClick = {},
            onRetryClick = {}
        )
    }
}
