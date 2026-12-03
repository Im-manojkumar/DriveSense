package com.drivesense.ai.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivesense.ai.domain.model.TripSummary
import com.drivesense.ai.ui.components.GradientBackground
import com.drivesense.ai.ui.components.riskScoreColor
import com.drivesense.ai.ui.theme.DriveColors
import com.drivesense.ai.utils.formatDateTime
import com.drivesense.ai.utils.formatDuration
import com.drivesense.ai.utils.shareCsv
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    viewModel: HistoryViewModel = viewModel(),
) {
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var tripToDelete by remember { mutableStateOf<TripSummary?>(null) }

    GradientBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DriveColors.TextPrimary)
                }
                Text("Trip history", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                if (!trips.isNullOrEmpty()) {
                    TextButton(onClick = {
                        scope.launch {
                            exportMessage = try {
                                shareCsv(context, viewModel.exportCsv())
                                null
                            } catch (e: Exception) {
                                "Export failed: ${e.message ?: e.javaClass.simpleName}"
                            }
                        }
                    }) { Text("Export", color = DriveColors.ElectricBlue) }
                    TextButton(onClick = { confirmClear = true }) { Text("Clear", color = DriveColors.HighRisk) }
                }
            }
            exportMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = DriveColors.HighRisk) }

            val list = trips
            when {
                list == null -> Unit
                list.isEmpty() -> Column(Modifier.padding(top = 32.dp, start = 4.dp)) {
                    Text("No trips yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Finished monitoring sessions are saved here, on this phone only.",
                        style = MaterialTheme.typography.bodyLarge, color = DriveColors.TextSecondary,
                    )
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    items(list, key = { it.id }) { trip ->
                        val riskColor = riskScoreColor(trip.averageRisk)
                        Surface(shape = RoundedCornerShape(14.dp), color = DriveColors.Card, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.height(IntrinsicSize.Min).clickable { onOpenTrip(trip.id) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.width(4.dp).fillMaxHeight().background(riskColor))
                                Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp)) {
                                    Text(formatDateTime(trip.startTimeMillis), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${formatDuration(trip.durationSec)}  ·  ${trip.totalAlerts} warnings",
                                        style = MaterialTheme.typography.bodyMedium, color = DriveColors.TextSecondary,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${trip.averageRisk}", style = MaterialTheme.typography.headlineMedium, color = riskColor)
                                    Text("avg risk", style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary)
                                }
                                IconButton(onClick = { tripToDelete = trip }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete trip", tint = DriveColors.TextTertiary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all history?") },
            text = { Text("All saved trips and their events will be permanently removed from this phone.") },
            confirmButton = { TextButton(onClick = { viewModel.clearAll(); confirmClear = false }) { Text("Delete all") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
    tripToDelete?.let { trip ->
        AlertDialog(
            onDismissRequest = { tripToDelete = null },
            title = { Text("Delete this trip?") },
            text = { Text(formatDateTime(trip.startTimeMillis)) },
            confirmButton = { TextButton(onClick = { viewModel.delete(trip.id); tripToDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { tripToDelete = null }) { Text("Cancel") } },
        )
    }
}
