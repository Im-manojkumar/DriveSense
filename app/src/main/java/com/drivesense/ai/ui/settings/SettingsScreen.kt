package com.drivesense.ai.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivesense.ai.BuildConfig
import com.drivesense.ai.alerts.VoiceStatus
import com.drivesense.ai.data.preferences.AlertSettings
import com.drivesense.ai.domain.model.BehaviorConfig
import com.drivesense.ai.domain.model.Sensitivity
import com.drivesense.ai.ui.components.GradientBackground
import com.drivesense.ai.ui.components.HairlineDivider
import com.drivesense.ai.ui.components.SectionHeader
import com.drivesense.ai.ui.theme.DriveColors
import com.drivesense.ai.utils.hasLocationPermission
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val alerts by viewModel.alertSettings.collectAsStateWithLifecycle()
    val monitoring by viewModel.monitoringSettings.collectAsStateWithLifecycle()
    val voiceStatus by viewModel.voiceStatus.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()
    val historyMessage by viewModel.historyMessage.collectAsStateWithLifecycle()

    // Slider positions are held locally while dragging and saved when the drag ends.
    var volume by remember(alerts.volume) { mutableFloatStateOf(alerts.volume) }
    var cooldown by remember(alerts.cooldownSec) { mutableFloatStateOf(alerts.cooldownSec.toFloat()) }
    val context = LocalContext.current
    var locationNote by remember { mutableStateOf<String?>(null) }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setOnlyWhenDriving(granted)
        locationNote = if (granted) null else "Location permission is needed to read speed, so this stays off."
    }
    var confirmClear by remember { mutableStateOf(false) }

    GradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DriveColors.TextPrimary)
                }
                Text("Settings", style = MaterialTheme.typography.headlineLarge)
            }

            Group("Alerts") {
                ToggleRow("Spoken warnings", "Visual warnings always stay on.", alerts.voiceEnabled, viewModel::setVoiceEnabled)
                RowDivider()
                ToggleRow("Vibration", "Short for warnings, long for severe ones.", alerts.vibrationEnabled, viewModel::setVibrationEnabled)
                RowDivider()
                ToggleRow(
                    "Alarm tone",
                    "Loud tone on the alarm volume for high risk or repeated drowsiness. Three drowsiness alerts in 10 minutes also suggest a break.",
                    alerts.alarmToneEnabled,
                    viewModel::setAlarmToneEnabled,
                )
                RowDivider()
                SliderRow(
                    title = "Voice volume",
                    value = "${(volume * 100).roundToInt()}%",
                    hint = "Relative to the phone's media volume.",
                    slider = {
                        AccentSlider(
                            value = volume,
                            onValueChange = { volume = it },
                            onFinished = { viewModel.setVolume(volume) },
                            range = 0.1f..1f,
                        )
                    },
                )
                RowDivider()
                SliderRow(
                    title = "Cooldown",
                    value = "${cooldown.roundToInt()} s",
                    hint = "Minimum time between spoken warnings. A more severe warning can break in after 3 s.",
                    slider = {
                        AccentSlider(
                            value = cooldown,
                            onValueChange = { cooldown = it },
                            onFinished = { viewModel.setCooldownSec(cooldown.roundToInt()) },
                            range = AlertSettings.MIN_COOLDOWN_SEC.toFloat()..AlertSettings.MAX_COOLDOWN_SEC.toFloat(),
                            steps = (AlertSettings.MAX_COOLDOWN_SEC - AlertSettings.MIN_COOLDOWN_SEC) / 5 - 1,
                        )
                    },
                )
                RowDivider()
                ValueRow(
                    "Voice engine",
                    when (voiceStatus) {
                        VoiceStatus.INITIALIZING -> "Starting"
                        VoiceStatus.READY -> "Ready"
                        VoiceStatus.UNAVAILABLE -> "Unavailable"
                    },
                    if (voiceStatus == VoiceStatus.UNAVAILABLE) DriveColors.Warning else DriveColors.Safe,
                )
                RowDivider()
                ActionRow("Test voice alert", subtitle = testResult, onClick = viewModel::testAlert)
                RowDivider()
                ActionRow("Test alarm tone and vibration", onClick = viewModel::testEffects)
            }

            Group("Detection") {
                ChoiceRow(
                    "Drowsiness sensitivity",
                    "Eyes closed for %.1f s counts as a long closure.".format(
                        BehaviorConfig.forSensitivity(monitoring.drowsinessSensitivity, Sensitivity.MEDIUM).drowsiness.longClosureMs / 1000f,
                    ),
                    monitoring.drowsinessSensitivity,
                    viewModel::setDrowsinessSensitivity,
                )
                RowDivider()
                ChoiceRow(
                    "Distraction sensitivity",
                    "Looking away for %.1f s counts as distraction.".format(
                        BehaviorConfig.forSensitivity(Sensitivity.MEDIUM, monitoring.distractionSensitivity).distraction.distractionMs / 1000f,
                    ),
                    monitoring.distractionSensitivity,
                    viewModel::setDistractionSensitivity,
                )
            }
            Footnote("Higher sensitivity warns sooner but may raise more false alerts. Applies from the next session.")

            Group("While driving") {
                ToggleRow(
                    "Floating window",
                    "When you leave the app during a session, monitoring continues in a small window over other apps such as navigation. " +
                        "Tap the window to come back. Closing it pauses analysis.",
                    monitoring.pipEnabled,
                    viewModel::setPipEnabled,
                )
                RowDivider()
                ToggleRow(
                    "Dim screen",
                    "Lowers screen brightness during a session to save battery and heat. Alerts still show and speak.",
                    monitoring.dimScreen,
                    viewModel::setDimScreen,
                )
                RowDivider()
                ToggleRow(
                    "Pause alerts when parked",
                    "Uses GPS speed. Alerts pause after 2 minutes below about 10 km/h, so a red light never silences a warning. " +
                        "Without a GPS fix alerts stay on. Speed is read only; no location is stored or sent." +
                        (locationNote?.let { "\n$it" } ?: ""),
                    monitoring.onlyWhenDriving,
                ) { on ->
                    when {
                        !on -> { locationNote = null; viewModel.setOnlyWhenDriving(false) }
                        context.hasLocationPermission() -> viewModel.setOnlyWhenDriving(true)
                        else -> locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                }
            }

            Group("Evaluation") {
                ToggleRow(
                    "Validation mode",
                    "Adds buttons to the monitoring screen so you can label what you are doing (normal, eyes closed, yawning, looking away). " +
                        "The trip summary then compares your labels with what the app detected, with detection rates and false alarms.",
                    monitoring.validationMode,
                    viewModel::setValidationMode,
                )
            }

            Group("Display") {
                ToggleRow(
                    "Camera preview",
                    "Off hides the picture; analysis keeps running.",
                    monitoring.showCameraPreview,
                    viewModel::setShowCameraPreview,
                )
                RowDivider()
                ToggleRow(
                    "Face landmarks",
                    "Draws tracked eye, mouth and face points over the preview.",
                    monitoring.showLandmarks,
                    viewModel::setShowLandmarks,
                )
            }

            Group("Performance") {
                ToggleRow(
                    "GPU acceleration",
                    "Experimental. Falls back to the CPU if the GPU cannot be used. The monitoring screen shows which one is running. Applies from the next session.",
                    monitoring.useGpu,
                    viewModel::setUseGpu,
                )
            }

            Group("Privacy") {
                TextBlock(
                    "Video is analysed on this phone. No video or face images are uploaded or saved, and the app has no backend. " +
                        "Only trip statistics and event times are stored locally.",
                )
                RowDivider()
                ToggleRow(
                    "Save trip history",
                    "When off, finished sessions are not stored and no summary is shown.",
                    monitoring.saveHistory,
                    viewModel::setSaveHistory,
                )
                RowDivider()
                ActionRow(
                    "Delete all trip history",
                    subtitle = historyMessage,
                    titleColor = DriveColors.HighRisk,
                    onClick = { confirmClear = true },
                )
            }

            Group("About") {
                ValueRow("DriveSense AI", "v${BuildConfig.VERSION_NAME}", DriveColors.TextSecondary)
                RowDivider()
                TextBlock("On-device AI driver monitoring and risk assessment. An academic prototype.")
                RowDivider()
                TextBlock("Face landmarks by Google MediaPipe. Typeface Barlow, under the SIL Open Font License.")
                RowDivider()
                TextBlock(
                    "A driver-assistance prototype, not a certified automotive safety system. It cannot guarantee accident " +
                        "prevention. Camera position, lighting, sunglasses and device quality affect accuracy. The risk score is " +
                        "a prototype indicator, not a medically validated fatigue score.",
                )
            }
            Box(Modifier.padding(bottom = 16.dp))
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all history?") },
            text = { Text("All saved trips and their events will be permanently removed from this phone.") },
            confirmButton = { TextButton(onClick = { viewModel.clearHistory(); confirmClear = false }) { Text("Delete all") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

// ---- building blocks: one surface per group, rows separated by hairlines ---------------------------------------

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
        SectionHeader(title)
        Surface(shape = RoundedCornerShape(14.dp), color = DriveColors.Card, modifier = Modifier.fillMaxWidth()) {
            Column { content() }
        }
    }
}

@Composable
private fun RowDivider() = HairlineDivider(Modifier.padding(horizontal = 16.dp))

@Composable
private fun Footnote(text: String) {
    Text(text, modifier = Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall, color = DriveColors.TextTertiary)
}

@Composable
private fun TextBlock(text: String) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = DriveColors.TextSecondary,
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = DriveColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DriveColors.ElectricBlue,
                uncheckedThumbColor = DriveColors.TextSecondary,
                uncheckedTrackColor = DriveColors.Raised,
                uncheckedBorderColor = DriveColors.CardBorder,
            ),
        )
    }
}

@Composable
private fun SliderRow(title: String, value: String, hint: String, slider: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(value, style = MaterialTheme.typography.titleMedium, color = DriveColors.ElectricBlue)
        }
        slider()
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = DriveColors.TextSecondary)
    }
}

@Composable
private fun AccentSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onFinished: () -> Unit,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onFinished,
        valueRange = range,
        steps = steps,
        colors = SliderDefaults.colors(
            thumbColor = DriveColors.ElectricBlue,
            activeTrackColor = DriveColors.ElectricBlue,
            inactiveTrackColor = DriveColors.Raised,
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent,
        ),
    )
}

@Composable
private fun ValueRow(title: String, value: String, valueColor: Color) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}

@Composable
private fun ActionRow(title: String, onClick: () -> Unit, subtitle: String? = null, titleColor: Color = DriveColors.ElectricBlue) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = DriveColors.TextSecondary)
    }
}

/** A three-way selector: one rounded track with the chosen option filled. */
@Composable
private fun ChoiceRow(title: String, hint: String, selected: Sensitivity, onSelect: (Sensitivity) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(10.dp)).background(DriveColors.Raised).padding(3.dp),
        ) {
            Sensitivity.entries.forEach { level ->
                val on = level == selected
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (on) DriveColors.ElectricBlue else Color.Transparent)
                        .clickable { onSelect(level) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        level.name.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) Color.White else DriveColors.TextSecondary,
                    )
                }
            }
        }
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = DriveColors.TextSecondary)
    }
}
