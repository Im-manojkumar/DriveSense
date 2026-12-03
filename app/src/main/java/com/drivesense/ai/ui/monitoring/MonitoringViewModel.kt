package com.drivesense.ai.ui.monitoring

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drivesense.ai.DriveSenseApp
import com.drivesense.ai.alerts.AlertController
import com.drivesense.ai.alerts.AndroidAlertEffects
import com.drivesense.ai.alerts.AlertRecord
import com.drivesense.ai.alerts.DrivingGate
import com.drivesense.ai.alerts.SpeedMonitor
import com.drivesense.ai.alerts.AudioAlertManager
import com.drivesense.ai.alerts.VoiceStatus
import com.drivesense.ai.data.preferences.AlertSettings
import com.drivesense.ai.data.preferences.MonitoringSettings
import com.drivesense.ai.domain.model.BehaviorConfig
import com.drivesense.ai.domain.model.SessionConfig
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import com.drivesense.ai.camera.FrameStats
import com.drivesense.ai.domain.model.FaceAnalysis
import com.drivesense.ai.domain.model.FrameResult
import com.drivesense.ai.domain.model.DriverAssessment
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.FinishedTrip
import com.drivesense.ai.domain.model.LabelSpan
import com.drivesense.ai.domain.model.ValidationLabel
import com.drivesense.ai.domain.model.SafetyEventType
import com.drivesense.ai.domain.model.TripEvent
import com.drivesense.ai.domain.model.TripSample
import com.drivesense.ai.utils.DeviceHealth
import com.drivesense.ai.utils.deviceHealthFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class MonitoringUiState(
    val cameraActive: Boolean = false,
    val elapsedSeconds: Long = 0,
    val error: String? = null,
    val frameStats: FrameStats? = null,
    val face: FaceAnalysis? = null,
    val assessment: DriverAssessment? = null,
    /** Newest first, capped at [MAX_EVENTS]. Persisted to Room in Phase 6. */
    val events: List<SafetyEvent> = emptyList(),
    val drowsinessEvents: Int = 0,
    val yawningEvents: Int = 0,
    val distractionEvents: Int = 0,
    val averageRisk: Int = 0,
    val maxRisk: Int = 0,
    /** Time series for the trip charts, one point every [SAMPLE_EVERY_SEC] seconds. */
    val samples: List<TripSample> = emptyList(),
    /** Alert currently shown as a banner; cleared after [BANNER_MS]. */
    val activeAlert: AlertRecord? = null,
    /** Every alert issued this session, newest first. */
    val alerts: List<AlertRecord> = emptyList(),
    val voiceStatus: VoiceStatus = VoiceStatus.INITIALIZING,
    /** "Pause alerts when parked" is on and the vehicle is parked, so alerts are not firing. */
    val alertsPaused: Boolean = false,
    /** "Pause alerts when parked" is on but speed cannot be read, so alerts stay on. */
    val speedUnavailable: Boolean = false,
    /** One-off information for the driver, for example that the GPU option was switched off. */
    val notice: String? = null,
    /** Validation mode: the behaviour the driver says they are doing right now, and the finished stretches so far. */
    val activeLabel: ValidationLabel? = null,
    val labels: List<LabelSpan> = emptyList(),
    val health: DeviceHealth = DeviceHealth(),
)

private const val MAX_EVENTS = 500
private const val MIN_TRIP_SEC = 5L
private const val SAMPLE_EVERY_SEC = 5
private const val AUTOSAVE_EVERY_SEC = 60L
private const val MAX_SAMPLES = 4000
private const val BANNER_MS = 6_000L

class MonitoringViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(MonitoringUiState())
    val state: StateFlow<MonitoringUiState> = _state.asStateFlow()

    private val audio = AudioAlertManager(app)
    private val gate = DrivingGate()
    private val speedMonitor = SpeedMonitor(app) { speed ->
        gate.onSpeed(speed, SystemClock.elapsedRealtime())
        updatePauseState()
    }
    private val effects = AndroidAlertEffects(app)
    private val alertController = AlertController(audio, effects = effects)
    @Volatile private var alertSettings = AlertSettings()
    private var timerJob: Job? = null
    private var bannerJob: Job? = null
    private var riskSum = 0L
    private var riskSamples = 0L
    @Volatile private var startWallMs = 0L
    @Volatile private var startElapsedMs = 0L
    private var nextSampleSec = 0
    private var lastBlinkCount = 0
    private var saving = false
    private val saveMutex = Mutex()
    private var draftTripId: Long? = null
    private var nextAutosaveSec = AUTOSAVE_EVERY_SEC
    private var currentLabel: ValidationLabel? = null
    private var currentLabelStartMs = 0L
    private val repository = (app as DriveSenseApp).tripRepository
    private val preferences = (app as DriveSenseApp).preferences

    /** Live display switches (preview, landmarks) and the history-saving choice. */
    val settings: StateFlow<MonitoringSettings> = preferences.monitoringSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, MonitoringSettings())

    init {
        viewModelScope.launch {
            (app as DriveSenseApp).preferences.alertSettings.collect { s -> alertSettings = s }
        }
        viewModelScope.launch {
            settings.collect { s ->
                if (s.onlyWhenDriving) {
                    val ok = speedMonitor.start()
                    _state.update { it.copy(speedUnavailable = !ok) }
                } else {
                    speedMonitor.stop()
                    gate.reset()
                    _state.update { it.copy(speedUnavailable = false) }
                }
                updatePauseState()
            }
        }
        viewModelScope.launch {
            audio.status.collect { v -> _state.update { it.copy(voiceStatus = v) } }
        }
        viewModelScope.launch {
            deviceHealthFlow(app).collect { health -> _state.update { it.copy(health = health) } }
        }
    }

    /** Detection thresholds for this session, from the sensitivity settings. Read once, at session start. */
    suspend fun sessionConfig(): SessionConfig {
        val s = preferences.monitoringSettings.first()
        return SessionConfig(
            behavior = BehaviorConfig.forSensitivity(s.drowsinessSensitivity, s.distractionSensitivity),
            useGpu = s.useGpu,
        )
    }

    fun onCameraStarted() {
        if (timerJob != null) return
        _state.update { it.copy(cameraActive = true) }
        val startedAt = SystemClock.elapsedRealtime()
        startElapsedMs = startedAt
        startWallMs = System.currentTimeMillis()
        timerJob = viewModelScope.launch {
            while (true) {
                val seconds = (SystemClock.elapsedRealtime() - startedAt) / 1000
                _state.update { it.copy(elapsedSeconds = seconds) }
                updatePauseState()
                if (seconds >= nextAutosaveSec) {
                    nextAutosaveSec = seconds + AUTOSAVE_EVERY_SEC
                    autosave()
                }
                delay(1000)
            }
        }
    }

    /** A failure after the camera is already running (for example the AI engine) keeps the session and timer going. */
    fun onCameraError(message: String) {
        if (!_state.value.cameraActive) {
            timerJob?.cancel()
            timerJob = null
        }
        _state.update { it.copy(error = message) }
    }

    /** Called from the analysis thread; all state access goes through the thread-safe StateFlow. */
    fun onFrameResult(result: FrameResult) {
        val assessment = result.assessment
        if (assessment.newEvents.isNotEmpty()) {
            // Hop to the main thread so alert policy state is only touched from one thread.
            viewModelScope.launch { raiseAlert(assessment.newEvents) }
        }
        riskSum += assessment.risk.score
        riskSamples++

        result.face.eyes?.let { lastBlinkCount = it.blinkCount }
        var sample: TripSample? = null
        if (startElapsedMs > 0) {
            val offset = ((SystemClock.elapsedRealtime() - startElapsedMs) / 1000).toInt()
            if (offset >= nextSampleSec) {
                nextSampleSec = offset + SAMPLE_EVERY_SEC
                sample = TripSample(offset, assessment.risk.score, assessment.drowsiness.perclos, lastBlinkCount)
            }
        }
        val newSample = sample
        _state.update { s ->
            val newEvents = assessment.newEvents
            s.copy(
                face = result.face,
                assessment = assessment,
                events = if (newEvents.isEmpty()) s.events else (newEvents.reversed() + s.events).take(MAX_EVENTS),
                drowsinessEvents = s.drowsinessEvents + newEvents.count { it.type == SafetyEventType.DROWSINESS },
                yawningEvents = s.yawningEvents + newEvents.count { it.type == SafetyEventType.YAWNING },
                distractionEvents = s.distractionEvents + newEvents.count { it.type == SafetyEventType.DISTRACTION },
                averageRisk = (riskSum / riskSamples).toInt(),
                maxRisk = maxOf(s.maxRisk, assessment.risk.score),
                samples = if (newSample == null || s.samples.size >= MAX_SAMPLES) s.samples else s.samples + newSample,
            )
        }
    }

    /**
     * Ends the session and saves it. [onDone] receives the new trip id, or null when nothing was saved
     * (camera never started, session shorter than [MIN_TRIP_SEC], or a storage error).
     */
    fun stopAndSave(onDone: (Long?) -> Unit) {
        if (saving) return
        saving = true
        timerJob?.cancel()
        timerJob = null
        val durationSec = if (startElapsedMs > 0) (SystemClock.elapsedRealtime() - startElapsedMs) / 1000 else 0L
        if (!settings.value.saveHistory) {
            // The driver turned history off: do not keep an autosaved draft either.
            val draft = draftTripId
            viewModelScope.launch {
                if (draft != null) saveMutex.withLock { runCatching { repository.delete(draft) } }
                onDone(null)
            }
            return
        }
        if (startWallMs == 0L || riskSamples == 0L || durationSec < MIN_TRIP_SEC) {
            onDone(null)
            return
        }
        closeCurrentLabel(sessionMs())
        val trip = buildTrip(durationSec)
        viewModelScope.launch {
            val id = saveMutex.withLock {
                try {
                    repository.save(trip, draftTripId)
                } catch (e: Exception) {
                    android.util.Log.e("MonitoringViewModel", "Saving trip failed", e)
                    null
                }
            }
            onDone(id)
        }
    }

    private fun sessionMs(): Long = SystemClock.elapsedRealtime() - startElapsedMs

    /** Validation mode: tap a behaviour to start labelling it, tap it again (or another one) to end that stretch. */
    fun setLabel(label: ValidationLabel) {
        if (startElapsedMs == 0L) return
        val previous = currentLabel
        closeCurrentLabel(sessionMs())
        if (label != previous) {
            currentLabel = label
            currentLabelStartMs = sessionMs()
        }
        _state.update { it.copy(activeLabel = currentLabel) }
    }

    private fun closeCurrentLabel(nowMs: Long) {
        val label = currentLabel ?: return
        if (nowMs > currentLabelStartMs) {
            _state.update { it.copy(labels = it.labels + LabelSpan(label, currentLabelStartMs, nowMs)) }
        }
        currentLabel = null
        _state.update { it.copy(activeLabel = null) }
    }

    private fun buildTrip(durationSec: Long): FinishedTrip {
        val s = _state.value
        val open = currentLabel?.let { LabelSpan(it, currentLabelStartMs, sessionMs()) }
        val alerted = s.alerts.map { it.event }.toSet()
        return FinishedTrip(
            startTimeMillis = startWallMs,
            durationSec = durationSec,
            averageRisk = s.averageRisk,
            maxRisk = s.maxRisk,
            events = s.events.reversed().map { TripEvent(it, it in alerted) },
            totalAlerts = s.alerts.size,
            samples = s.samples,
            labels = if (open != null && open.endMs > open.startMs) s.labels + open else s.labels,
        )
    }

    /**
     * Every minute the trip so far is written to the database, so a crash, a dead battery or a killed app leaves a
     * trip up to a minute short instead of nothing. The final save rewrites the same row.
     */
    private fun autosave() {
        if (!settings.value.saveHistory || saving || riskSamples == 0L) return
        val trip = buildTrip((SystemClock.elapsedRealtime() - startElapsedMs) / 1000)
        viewModelScope.launch {
            saveMutex.withLock {
                if (saving) return@withLock // the final save is taking over
                try {
                    draftTripId = repository.save(trip, draftTripId)
                } catch (e: Exception) {
                    android.util.Log.w("MonitoringViewModel", "Autosave failed", e)
                }
            }
        }
    }

    private fun updatePauseState() {
        val paused = settings.value.onlyWhenDriving && !gate.allowsAlerts(SystemClock.elapsedRealtime())
        _state.update { if (it.alertsPaused == paused) it else it.copy(alertsPaused = paused) }
    }

    private fun raiseAlert(events: List<SafetyEvent>) {
        // Events stay in the trip timeline either way; parked alerts just do not fire.
        if (settings.value.onlyWhenDriving && !gate.allowsAlerts(SystemClock.elapsedRealtime())) return
        val record = alertController.handle(events, alertSettings) ?: return
        _state.update { it.copy(activeAlert = record, alerts = listOf(record) + it.alerts) }
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(BANNER_MS)
            _state.update { it.copy(activeAlert = null) }
        }
    }

    override fun onCleared() {
        audio.shutdown()
        effects.release()
        speedMonitor.stop()
        super.onCleared()
    }

    /** The GPU failed while running: the analyzer already moved to CPU, so turn the option off for next time. */
    fun onGpuFallback() {
        viewModelScope.launch { preferences.setUseGpu(false) }
        _state.update { it.copy(notice = "GPU acceleration is not supported on this phone. Switched to CPU and turned the option off.") }
    }

    fun onFrameStats(stats: FrameStats) {
        _state.update { it.copy(frameStats = stats) }
    }
}
