package com.drivesense.ai.ui.monitoring

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import com.drivesense.ai.domain.SetupReadiness
import com.drivesense.ai.utils.PipState
import com.drivesense.ai.utils.SessionState
import com.drivesense.ai.utils.findActivity
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivesense.ai.alerts.VoiceStatus
import com.drivesense.ai.camera.DriveCameraManager
import com.drivesense.ai.ui.alerts.AlertBanner
import com.drivesense.ai.ui.components.DriveCard
import com.drivesense.ai.domain.model.DetectionQuality
import com.drivesense.ai.domain.model.DrowsinessLevel
import com.drivesense.ai.domain.model.EyeState
import com.drivesense.ai.domain.model.DriverStatus
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.HeadDirection
import com.drivesense.ai.ui.components.DestructiveButton
import com.drivesense.ai.ui.components.RiskGauge
import com.drivesense.ai.ui.components.StatusRow
import com.drivesense.ai.ui.theme.DriveColors
import com.drivesense.ai.utils.hasCameraPermission

/**
 * Live preview, landmark overlay, driver status and risk indicator from the AI pipeline.
 * Every value is computed from real camera frames. Alerts are shown as a banner and spoken via text-to-speech.
 */
@Composable
fun MonitoringScreen(
    onFinished: (tripId: Long?) -> Unit,
    viewModel: MonitoringViewModel = viewModel(),
) {
    val context = LocalContext.current
    val stop: () -> Unit = { viewModel.stopAndSave(onFinished) }
    BackHandler(onBack = stop)
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Status panel height in dp. 0 = collapsed to a one-line summary; drag the handle to resize.
    var panelDp by rememberSaveable { mutableFloatStateOf(DEFAULT_PANEL_DP) }
    val maxPanelDp = LocalConfiguration.current.screenHeightDp * 0.6f
    val collapsed = panelDp < COLLAPSE_BELOW_DP
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val inPip = PipState.inPip

    // Positioning check: shown until the face has been well placed for two seconds, or the driver skips it.
    var setupDone by rememberSaveable { mutableStateOf(false) }
    val setupCheck = SetupReadiness.check(state.face)
    LaunchedEffect(setupCheck.ready) {
        if (setupCheck.ready) {
            delay(2000)
            setupDone = true
        }
    }
    val showSetup = !setupDone && state.error == null && !inPip

    // Tell the activity whether a session is running, so leaving the app can shrink it into a floating window.
    LaunchedEffect(state.cameraActive) { SessionState.monitoring = state.cameraActive }
    LaunchedEffect(settings.pipEnabled) { SessionState.pipEnabled = settings.pipEnabled }
    DisposableEffect(Unit) { onDispose { SessionState.monitoring = false } }

    // Optional dim mode: lower the window brightness for the session and always restore it afterwards.
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(settings.dimScreen, activity) {
        val window = activity?.window
        if (window != null && settings.dimScreen) {
            window.attributes = window.attributes.apply { screenBrightness = DIM_BRIGHTNESS }
        }
        onDispose {
            if (window != null) {
                window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
            }
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            keepScreenOn = true // monitoring must not be interrupted by screen timeout
        }
    }
    val cameraManager = remember { DriveCameraManager(context) }

    LaunchedEffect(Unit) {
        if (!context.hasCameraPermission()) {
            viewModel.onCameraError("Camera permission is not granted. Enable it in system settings to monitor.")
            return@LaunchedEffect
        }
        val config = viewModel.sessionConfig()
        cameraManager.start(
            lifecycleOwner = lifecycleOwner,
            config = config,
            surfaceProvider = previewView.surfaceProvider,
            onStarted = viewModel::onCameraStarted,
            onError = viewModel::onCameraError,
            onResult = viewModel::onFrameResult,
            onStats = viewModel::onFrameStats,
            onGpuFallback = viewModel::onGpuFallback,
        )
    }
    DisposableEffect(Unit) { onDispose { cameraManager.stop() } }

    Box(Modifier.fillMaxSize().background(DriveColors.Navy)) {
        // Hidden with alpha, not removed, so the camera keeps its surface and analysis continues.
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize().alpha(if (settings.showCameraPreview) 1f else 0f),
        )
        if (settings.showLandmarks) FaceOverlay(state.face)

        if (inPip) {
            PipOverlay(state)
        } else {
        if (showSetup) FaceGuideOval(setupCheck.ready)
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp)) {
        // Top bar: active indicator + elapsed time
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xCC0A0D12))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
                    initialValue = 0.3f, targetValue = 1f, label = "pulseAlpha",
                    animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
                )
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .alpha(if (state.cameraActive) pulse else 1f)
                        .background(if (state.cameraActive) DriveColors.HighRisk else DriveColors.TextSecondary),
                )
                Text(
                    if (state.cameraActive) "Monitoring" else "Camera off",
                    modifier = Modifier.padding(start = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(formatElapsed(state.elapsedSeconds), style = MaterialTheme.typography.titleMedium, color = DriveColors.TextPrimary)
        }
        state.notice?.let {
            Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = DriveColors.Warning)
        }
        if (state.alertsPaused) {
            Text(
                "Parked: alerts are paused until the vehicle moves (GPS speed).",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall, color = DriveColors.Warning,
            )
        }
        if (state.speedUnavailable) {
            Text(
                "GPS speed unavailable (permission or GPS off): alerts stay on.",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall, color = DriveColors.Warning,
            )
        }
        if (showSetup) {
            SetupCard(setupCheck, onSkip = { setupDone = true }, modifier = Modifier.padding(top = 10.dp))
        }
        state.activeAlert?.let { AlertBanner(it, Modifier.padding(top = 10.dp)) }
        if (state.voiceStatus == VoiceStatus.UNAVAILABLE) {
            Text(
                "Voice alerts unavailable: no text-to-speech engine or voice data. Visual alerts still work.",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall, color = DriveColors.Warning,
            )
        }
        }

        // Bottom panel
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val error = state.error
            if (error != null) {
                DriveCard(accent = DriveColors.HighRisk) {
                    Text("Problem", style = MaterialTheme.typography.titleMedium, color = DriveColors.HighRisk)
                    Text(error, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (state.health.lowBattery) {
                DriveCard(accent = DriveColors.Warning) {
                    Text(
                        "Low battery (${state.health.batteryPercent}%). Connect a charger to keep monitoring.",
                        style = MaterialTheme.typography.bodyMedium, color = DriveColors.Warning,
                    )
                }
            }
            if (state.health.overheating) {
                DriveCard(accent = DriveColors.HighRisk) {
                    Text(
                        "Device is overheating. Let it cool down or stop monitoring.",
                        style = MaterialTheme.typography.bodyMedium, color = DriveColors.HighRisk,
                    )
                }
            }

            val face = state.face
            val assessment = state.assessment
            val riskColor = assessment?.risk?.level?.color() ?: DriveColors.TextSecondary

            // Resize handle: drag up or down, or tap to collapse and expand.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .pointerInput(maxPanelDp) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            panelDp = (panelDp - dragAmount / density).coerceIn(0f, maxPanelDp)
                        }
                    }
                    .clickable { panelDp = if (collapsed) DEFAULT_PANEL_DP else 0f },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.width(56.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x66FFFFFF)),
                )
            }

            DriveCard(accent = riskColor) {
                if (collapsed) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "${assessment?.risk?.score ?: 0}/100  ${assessment?.risk?.level?.label() ?: "-"}",
                            style = MaterialTheme.typography.titleMedium, color = riskColor,
                        )
                        Text(
                            assessment?.status?.label() ?: "Starting AI...",
                            style = MaterialTheme.typography.labelLarge, color = riskColor,
                        )
                    }
                    if (face != null && face.quality != DetectionQuality.GOOD) {
                        Text(
                            "Detection may be unreliable (lighting or distance)",
                            Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.labelSmall, color = DriveColors.Warning,
                        )
                    }
                } else {
                    Column(Modifier.heightIn(max = panelDp.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RiskGauge(
                        score = assessment?.risk?.score ?: 0,
                        color = riskColor,
                        label = assessment?.risk?.level?.label() ?: "Starting",
                        modifier = Modifier.padding(end = 14.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        StatusRow(
                            "Status",
                            assessment?.status?.label() ?: "Starting AI...",
                            riskColor,
                        )
                        StatusRow(
                            "Eyes",
                            face?.eyes?.let { if (it.state == EyeState.CLOSED) "Closed" else "Open" } ?: "-",
                            if (face?.eyes?.state == EyeState.CLOSED) DriveColors.Warning else DriveColors.Safe,
                        )
                        StatusRow(
                            "Drowsiness",
                            assessment?.drowsiness?.level?.name?.titleCase() ?: "-",
                            when (assessment?.drowsiness?.level) {
                                DrowsinessLevel.HIGH -> DriveColors.HighRisk
                                DrowsinessLevel.MODERATE -> DriveColors.Warning
                                else -> DriveColors.Safe
                            },
                        )
                        StatusRow(
                            "Head",
                            face?.head?.direction?.name?.titleCase() ?: "-",
                            if (face?.head?.direction == HeadDirection.FORWARD) DriveColors.Safe else DriveColors.Cyan,
                        )
                        StatusRow(
                            "Gaze",
                            face?.gaze?.direction?.name?.titleCase() ?: "-",
                            when (face?.gaze?.direction) {
                                HeadDirection.FORWARD -> DriveColors.Safe
                                null, HeadDirection.CALIBRATING -> DriveColors.TextSecondary
                                else -> DriveColors.Warning
                            },
                        )
                        StatusRow(
                            "Yawning",
                            if (assessment?.yawn?.isYawning == true) "Yawn (est.)" else "None",
                            if (assessment?.yawn?.isYawning == true) DriveColors.Attention else DriveColors.Safe,
                        )
                    }
                }
                if (assessment != null && assessment.risk.level >= RiskLevel.WARNING) {
                    Text(
                        assessment.risk.reasons.joinToString(" | ").ifEmpty { "Unsafe behaviour detected" },
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium, color = riskColor,
                    )
                }
                val faceNote = when {
                    face == null -> null
                    face.quality == DetectionQuality.LOW_LIGHT ->
                        "Lighting on your face is too low or backlit. Detection may be unreliable."
                    face.quality == DetectionQuality.TOO_BRIGHT ->
                        "Image is overexposed. Avoid direct light on the camera. Detection may be unreliable."
                    !face.faceDetected -> "Face not detected. Check camera position and lighting."
                    !face.faceFullyInFrame -> "Face partly outside the frame. Re-aim the phone."
                    face.quality == DetectionQuality.FACE_TOO_SMALL ->
                        "Face is small in the frame. Move the phone closer for reliable detection."
                    face.head?.direction == HeadDirection.CALIBRATING || face.eyes?.calibrating == true ->
                        "Calibrating to your face. Look at the road with eyes relaxed and naturally open."
                    else -> null
                }
                if (faceNote != null) {
                    Text(faceNote, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = DriveColors.Warning)
                }
                Text(
                    "Drowsiness ${state.drowsinessEvents}  ·  Distraction ${state.distractionEvents}  ·  Yawning ${state.yawningEvents}  ·  Alerts ${state.alerts.size}",
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
                )
                val stats = state.frameStats
                Text(
                    buildString {
                        face?.let { if (it.brightness >= 0f) append("Light %.0f  ".format(it.brightness)) }
                        face?.eyes?.let { append("EAR %.2f (closed < %.2f)  ".format(it.ear, it.closedThreshold)) }
                        face?.mouth?.let { append("MAR %.2f (open > %.2f)  ".format(it.mar, it.openThreshold)) }
                        if (stats != null) append("%.0f FPS  %.0f ms %s".format(stats.fps, stats.avgProcessingMs, stats.engine))
                    }.ifEmpty { "Waiting for frames..." },
                    style = MaterialTheme.typography.labelSmall, color = DriveColors.TextSecondary,
                )
                Text(
                    "Prototype risk indicator, not a medical score.",
                    style = MaterialTheme.typography.labelSmall, color = DriveColors.TextTertiary,
                )
                    }
                }
            }
            if (settings.validationMode && !inPip) {
                LabelBar(state.activeLabel, viewModel::setLabel)
            }
            if (state.cameraActive && !collapsed) {
                TextButton(onClick = { cameraManager.recalibrate() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Recalibrate to my face", color = DriveColors.ElectricBlue)
                }
            }
            DestructiveButton("Stop monitoring", stop)
        }
        }
    }
}

private const val DIM_BRIGHTNESS = 0.06f

/** The floating-window layout: nothing but the risk score, the driver status and a coloured frame when it matters. */
@Composable
private fun BoxScope.PipOverlay(state: MonitoringUiState) {
    val assessment = state.assessment
    val level = assessment?.risk?.level
    val color = level?.color() ?: DriveColors.TextSecondary
    if (level != null && level >= RiskLevel.WARNING) {
        Box(Modifier.fillMaxSize().border(4.dp, color))
    }
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .padding(8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC0A0D12))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text("${assessment?.risk?.score ?: 0}", style = MaterialTheme.typography.headlineLarge, color = color)
        Text(assessment?.status?.label() ?: "Starting", style = MaterialTheme.typography.labelMedium, color = color)
    }
}

private const val DEFAULT_PANEL_DP = 300f
private const val COLLAPSE_BELOW_DP = 90f

private fun String.titleCase(): String = lowercase().replaceFirstChar { it.uppercase() }

private fun formatElapsed(seconds: Long): String =
    "%02d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60)

private fun RiskLevel.color(): Color = when (this) {
    RiskLevel.SAFE -> DriveColors.Safe
    RiskLevel.ATTENTION -> DriveColors.Attention
    RiskLevel.WARNING -> DriveColors.Warning
    RiskLevel.HIGH_RISK -> DriveColors.HighRisk
}

private fun RiskLevel.label(): String = when (this) {
    RiskLevel.SAFE -> "Safe"
    RiskLevel.ATTENTION -> "Attention"
    RiskLevel.WARNING -> "Warning"
    RiskLevel.HIGH_RISK -> "High risk"
}

private fun DriverStatus.label(): String = when (this) {
    DriverStatus.WAITING -> "Waiting"
    DriverStatus.ATTENTIVE -> "Attentive"
    DriverStatus.DROWSY -> "Drowsy"
    DriverStatus.DISTRACTED -> "Distracted"
    DriverStatus.YAWNING -> "Yawning (est.)"
    DriverStatus.FACE_NOT_VISIBLE -> "Face not visible"
}
