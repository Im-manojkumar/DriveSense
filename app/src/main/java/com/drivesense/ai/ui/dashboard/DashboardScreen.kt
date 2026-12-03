package com.drivesense.ai.ui.dashboard

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivesense.ai.ui.components.CheckLine
import com.drivesense.ai.ui.components.DriveCard
import com.drivesense.ai.ui.components.DriveSenseLogo
import com.drivesense.ai.ui.components.GradientBackground
import com.drivesense.ai.ui.components.HairlineDivider
import com.drivesense.ai.ui.components.ListRow
import com.drivesense.ai.ui.components.PrimaryButton
import com.drivesense.ai.ui.components.riskScoreColor
import com.drivesense.ai.ui.theme.DriveColors
import com.drivesense.ai.utils.aiEngineStatus
import com.drivesense.ai.utils.formatDuration
import com.drivesense.ai.utils.hasCameraPermission
import com.drivesense.ai.utils.hasFrontCamera
import com.drivesense.ai.utils.openAppSettings

@Composable
fun DashboardScreen(
    onStartMonitoring: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    viewModel: DashboardViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Re-check on resume so returning from system settings updates the status immediately.
    var cameraGranted by remember { mutableStateOf(context.hasCameraPermission()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { cameraGranted = context.hasCameraPermission() }

    var showSettingsDialog by remember { mutableStateOf(false) }
    val hasFrontCamera = remember { context.hasFrontCamera() }
    val ai = remember { context.aiEngineStatus() }
    val ready = cameraGranted && hasFrontCamera && ai.ok

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraGranted = granted
        if (granted) onStartMonitoring() else showSettingsDialog = true
    }

    GradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header: wordmark and a settings shortcut
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DriveSenseLogo(size = 30.dp)
                Spacer(Modifier.width(10.dp))
                Text("DriveSense", style = MaterialTheme.typography.headlineMedium)
                Text(" AI", style = MaterialTheme.typography.headlineMedium, color = DriveColors.ElectricBlue)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = DriveColors.TextSecondary)
                }
            }

            // Readiness
            DriveCard(accent = if (ready) DriveColors.CardBorder else DriveColors.Warning) {
                Text(
                    if (ready) "Ready to monitor" else "Setup needed",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    if (ready) "Mount the phone at eye level, facing you, then start."
                    else "Fix the items below before starting.",
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = DriveColors.TextSecondary,
                )
                CheckLine("Front camera", hasFrontCamera, if (hasFrontCamera) "Found" else "Not found")
                CheckLine("Camera access", cameraGranted, if (cameraGranted) "Allowed" else "Needed")
                CheckLine("Face analysis", ai.ok, ai.text)
            }

            PrimaryButton(
                text = "Start monitoring",
                icon = Icons.Filled.PlayArrow,
                onClick = {
                    when {
                        !hasFrontCamera -> Unit // the readiness card already says why
                        cameraGranted -> onStartMonitoring()
                        else -> permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
            )

            // Totals: one surface, two figures, a hairline between them
            Surface(shape = RoundedCornerShape(14.dp), color = DriveColors.Card, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(vertical = 16.dp)) {
                    Figure("Time monitored", formatDuration(state.totalMonitoringSeconds), Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(44.dp).background(DriveColors.CardBorder).align(Alignment.CenterVertically))
                    Figure("Warnings", state.totalWarnings.toString(), Modifier.weight(1f))
                }
            }

            // Latest trip
            val trip = state.lastTrip
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Latest trip", style = MaterialTheme.typography.labelMedium, color = DriveColors.TextSecondary, modifier = Modifier.padding(start = 4.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = DriveColors.Card, modifier = Modifier.fillMaxWidth()) {
                    if (trip == null) {
                        Text(
                            "No trips yet. A trip is saved when you stop a session.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = DriveColors.TextSecondary,
                        )
                    } else {
                        Row(
                            Modifier.clickable { onOpenTrip(trip.id) }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(trip.dateLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${trip.durationLabel}  ·  ${trip.warnings} warnings",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DriveColors.TextSecondary,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${trip.avgRisk}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = riskScoreColor(trip.avgRisk),
                                )
                                Text("avg risk", style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary)
                            }
                        }
                    }
                }
            }

            // Destinations
            Surface(shape = RoundedCornerShape(14.dp), color = DriveColors.Card, modifier = Modifier.fillMaxWidth()) {
                Column {
                    ListRow("Trip history", onClick = onOpenHistory, icon = Icons.AutoMirrored.Filled.List)
                    HairlineDivider(Modifier.padding(start = 52.dp))
                    ListRow("Settings", onClick = onOpenSettings, icon = Icons.Filled.Settings)
                }
            }

            if (!hasFrontCamera) {
                Text(
                    "This device has no front camera, so driver monitoring is unavailable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DriveColors.HighRisk,
                )
            }
            Text(
                "Driver-assistance prototype. Not a certified safety system.",
                style = MaterialTheme.typography.labelSmall,
                color = DriveColors.TextTertiary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Camera access needed") },
            text = { Text("Monitoring needs the front camera. If the system no longer shows the permission prompt, enable Camera for DriveSense AI in app settings.") },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false; context.openAppSettings() }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 20.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = DriveColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.headlineLarge)
    }
}
