package com.example.controladoriotderiegoadistancia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.TimerOff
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

private enum class AppSection(val label: String, val icon: ImageVector) {
    CONTROL("Control", Icons.Filled.Home),
    ACTIVITY("Actividad", Icons.Filled.QueryStats),
    ABOUT("Acerca de", Icons.Filled.Info)
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {

    private val viewModel: IrrigationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ControladorIoTDeRiegoADistanciaTheme {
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
            icon = Icons.Filled.TimerOff,
            title = "Rendimiento movil",
            body = "El prototipo es ligero para celulares Android de gama media: usa corrutinas para no bloquear el Main Thread, mantiene poca RAM ocupada y evita procesos intensivos que puedan provocar OOM Killer o Thermal Throttling."
        )
        InfoCard(
            icon = Icons.Filled.Info,
            title = "Seguridad y alcance",
            body = "Se simula un token en la capa de datos. En produccion se requeririan HTTPS, autenticacion, autorizacion, validacion de comandos y confirmacion real desde backend. La app no necesita permisos invasivos y aprovecha el sandboxing de Android."
        )
    }
}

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
            }
        }
    }
}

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
            MetricRow(label = "Ultima respuesta", value = uiState.message)
        }
    }
}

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

            Text(
                text = if (uiState.canActivate || uiState.canStop) {
                    "Acciones disponibles segun el estado remoto confirmado."
                } else {
                    "Las acciones se habilitaran cuando el sistema cambie de estado o finalice la espera."
                },
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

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
            MetricRow(label = "Ultimo mensaje", value = uiState.message)
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Text(uiState.statusSupportText, color = statusColor(uiState.status))
        }
    }
}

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

private fun extractLatency(detail: String): Long? {
    val marker = "Latencia: "
    val start = detail.indexOf(marker)
    if (start == -1) return null
    val value = detail.substring(start + marker.length).substringBefore(" ms")
    return value.toLongOrNull()
}

private fun logAccent(entry: CommandLogEntry): Color = when {
    entry.detail.startsWith("Exito") -> StatusActive
    entry.detail.startsWith("Timeout") -> StatusWarning
    else -> StatusError
}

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
