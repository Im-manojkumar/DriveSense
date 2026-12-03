package com.drivesense.ai.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drivesense.ai.DriveSenseApp
import com.drivesense.ai.alerts.AlertMessages
import com.drivesense.ai.alerts.AndroidAlertEffects
import com.drivesense.ai.alerts.AudioAlertManager
import com.drivesense.ai.alerts.VoiceStatus
import com.drivesense.ai.data.preferences.AlertSettings
import com.drivesense.ai.data.preferences.MonitoringSettings
import com.drivesense.ai.domain.model.Sensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val preferences = (app as DriveSenseApp).preferences
    private val tripRepository = (app as DriveSenseApp).tripRepository
    private val audio = AudioAlertManager(app)
    private val effects = AndroidAlertEffects(app)

    val alertSettings: StateFlow<AlertSettings> = preferences.alertSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AlertSettings())
    val monitoringSettings: StateFlow<MonitoringSettings> = preferences.monitoringSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, MonitoringSettings())
    val voiceStatus: StateFlow<VoiceStatus> = audio.status

    private val _historyMessage = MutableStateFlow<String?>(null)
    val historyMessage: StateFlow<String?> = _historyMessage.asStateFlow()

    private val _testResult = MutableStateFlow<String?>(null)
    val testResult: StateFlow<String?> = _testResult.asStateFlow()

    fun setVoiceEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setVoiceEnabled(enabled) }
    fun setVibrationEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setVibrationEnabled(enabled) }
    fun setAlarmToneEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setAlarmToneEnabled(enabled) }

    /** Plays the severe pattern (tone and long vibration) so the driver can check them. */
    fun testEffects() {
        effects.playAlarmTone()
        effects.vibrate(severe = true)
    }

    fun setVolume(volume: Float) = viewModelScope.launch { preferences.setAlertVolume(volume) }
    fun setCooldownSec(seconds: Int) = viewModelScope.launch { preferences.setAlertCooldownSec(seconds) }

    fun setDrowsinessSensitivity(value: Sensitivity) = viewModelScope.launch { preferences.setDrowsinessSensitivity(value) }
    fun setDistractionSensitivity(value: Sensitivity) = viewModelScope.launch { preferences.setDistractionSensitivity(value) }
    fun setShowCameraPreview(show: Boolean) = viewModelScope.launch { preferences.setShowCameraPreview(show) }
    fun setShowLandmarks(show: Boolean) = viewModelScope.launch { preferences.setShowLandmarks(show) }
    fun setPipEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setPipEnabled(enabled) }
    fun setValidationMode(enabled: Boolean) = viewModelScope.launch { preferences.setValidationMode(enabled) }
    fun setDimScreen(enabled: Boolean) = viewModelScope.launch { preferences.setDimScreen(enabled) }
    fun setOnlyWhenDriving(enabled: Boolean) = viewModelScope.launch { preferences.setOnlyWhenDriving(enabled) }
    fun setUseGpu(use: Boolean) = viewModelScope.launch { preferences.setUseGpu(use) }
    fun setSaveHistory(save: Boolean) = viewModelScope.launch { preferences.setSaveHistory(save) }

    fun clearHistory() {
        viewModelScope.launch {
            _historyMessage.value = try {
                tripRepository.clearAll()
                "All trip history was deleted from this phone."
            } catch (e: Exception) {
                "Could not delete history: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    /** Plays the test phrase at the current volume, regardless of the on/off switch, and reports the outcome. */
    fun testAlert() {
        _testResult.value = when {
            audio.status.value == VoiceStatus.INITIALIZING -> "Voice engine is still starting. Try again in a moment."
            audio.status.value == VoiceStatus.UNAVAILABLE ->
                "No text-to-speech engine or voice data is available. Install one in system settings."
            audio.speak(AlertMessages.TEST, alertSettings.value.volume) ->
                "Playing test alert. Output level also follows the phone's media volume."
            else -> "The speech engine refused the request."
        }
    }

    override fun onCleared() {
        audio.shutdown()
        effects.release()
        super.onCleared()
    }
}
