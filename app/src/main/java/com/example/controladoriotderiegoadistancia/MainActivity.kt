package com.example.controladoriotderiegoadistancia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.controladoriotderiegoadistancia.ui.theme.ControladorIoTDeRiegoADistanciaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: IrrigationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ControladorIoTDeRiegoADistanciaTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    IrrigationScreen(
                        uiState = uiState,
                        onDurationSelected = viewModel::updateDuration,
                        onActivateClick = viewModel::activateIrrigation,
                        onStopClick = viewModel::stopIrrigation,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun IrrigationScreen(
    uiState: IrrigationUiState,
    onDurationSelected: (Int) -> Unit,
    onActivateClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Riego IoT Control",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        StatusCard(uiState = uiState)

        DurationSelector(
            selectedDuration = uiState.selectedDurationMinutes,
            onDurationSelected = onDurationSelected
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onActivateClick,
                modifier = Modifier.weight(1f),
                enabled = !uiState.isBusy
            ) {
                Text("Activar riego")
            }

            OutlinedButton(
                onClick = onStopClick,
                modifier = Modifier.weight(1f),
                enabled = !uiState.isBusy
            ) {
                Text("Detener riego")
            }
        }

        if (uiState.isBusy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Esperando confirmacion asincrona del servidor...")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Latencia simulada: ${uiState.lastLatencyText}")
                Text("Estado remoto: ${uiState.remoteStateLabel}")
                Text("Ultimo mensaje: ${uiState.message}")
            }
        }

        CommandHistory(logs = uiState.commandLogs)
    }
}

@Composable
private fun StatusCard(uiState: IrrigationUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Estado actual", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = uiState.status.label,
                style = MaterialTheme.typography.headlineSmall,
                color = statusColor(uiState.status)
            )
            Text("Duracion seleccionada: ${uiState.selectedDurationMinutes} minutos")
        }
    }
}

@Composable
private fun DurationSelector(selectedDuration: Int, onDurationSelected: (Int) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Duracion del riego", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { duration ->
                    FilterChip(
                        selected = duration == selectedDuration,
                        onClick = { onDurationSelected(duration) },
                        label = { Text("$duration min") }
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandHistory(logs: List<CommandLogEntry>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Historial de comandos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            if (logs.isEmpty()) {
                Text("No hay comandos enviados todavia.")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs) { entry ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            tonalElevation = 2.dp,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(entry.title, fontWeight = FontWeight.SemiBold)
                                Text(entry.detail)
                                Text(entry.timestampLabel, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun statusColor(status: IrrigationStatus): Color = when (status) {
    IrrigationStatus.OFF -> MaterialTheme.colorScheme.onSurface
    IrrigationStatus.SENDING_PULSE -> MaterialTheme.colorScheme.primary
    IrrigationStatus.WAITING_CONFIRMATION -> MaterialTheme.colorScheme.primary
    IrrigationStatus.IRRIGATION_ACTIVE -> Color(0xFF2E7D32)
    IrrigationStatus.IRRIGATION_STOPPED -> Color(0xFF1565C0)
    IrrigationStatus.SERVER_ERROR -> MaterialTheme.colorScheme.error
    IrrigationStatus.TIMEOUT -> Color(0xFFE65100)
}

@Preview(showBackground = true)
@Composable
private fun IrrigationScreenPreview() {
    ControladorIoTDeRiegoADistanciaTheme {
        IrrigationScreen(
            uiState = IrrigationUiState(),
            onDurationSelected = {},
            onActivateClick = {},
            onStopClick = {}
        )
    }
}
