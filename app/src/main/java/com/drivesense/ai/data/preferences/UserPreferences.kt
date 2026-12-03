package com.drivesense.ai.data.preferences

import android.content.Context
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.drivesense.ai.domain.model.Sensitivity
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "drivesense_prefs")

/** User settings backed by DataStore. Sensitivity and privacy settings are added in Phase 8. */
class UserPreferences(private val context: Context) {

    private val data: Flow<Preferences> = context.dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    val onboardingCompleted: Flow<Boolean> = data.map { it[ONBOARDING_COMPLETED] ?: false }

    val alertSettings: Flow<AlertSettings> = data.map { p ->
        val defaults = AlertSettings()
        AlertSettings(
            voiceEnabled = p[VOICE_ENABLED] ?: defaults.voiceEnabled,
            volume = (p[ALERT_VOLUME] ?: defaults.volume).coerceIn(0f, 1f),
            cooldownSec = (p[ALERT_COOLDOWN_SEC] ?: defaults.cooldownSec)
                .coerceIn(AlertSettings.MIN_COOLDOWN_SEC, AlertSettings.MAX_COOLDOWN_SEC),
            vibrationEnabled = p[VIBRATION_ENABLED] ?: defaults.vibrationEnabled,
            alarmToneEnabled = p[ALARM_TONE_ENABLED] ?: defaults.alarmToneEnabled,
        )
    }

    val monitoringSettings: Flow<MonitoringSettings> = data.map { p ->
        val d = MonitoringSettings()
        MonitoringSettings(
            drowsinessSensitivity = p[DROWSINESS_SENSITIVITY].toSensitivity(d.drowsinessSensitivity),
            distractionSensitivity = p[DISTRACTION_SENSITIVITY].toSensitivity(d.distractionSensitivity),
            showCameraPreview = p[SHOW_PREVIEW] ?: d.showCameraPreview,
            showLandmarks = p[SHOW_LANDMARKS] ?: d.showLandmarks,
            saveHistory = p[SAVE_HISTORY] ?: d.saveHistory,
            useGpu = p[USE_GPU] ?: d.useGpu,
            onlyWhenDriving = p[ONLY_WHEN_DRIVING] ?: d.onlyWhenDriving,
            pipEnabled = p[PIP_ENABLED] ?: d.pipEnabled,
            dimScreen = p[DIM_SCREEN] ?: d.dimScreen,
            validationMode = p[VALIDATION_MODE] ?: d.validationMode,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[VOICE_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[VIBRATION_ENABLED] = enabled }
    }

    suspend fun setAlarmToneEnabled(enabled: Boolean) {
        context.dataStore.edit { it[ALARM_TONE_ENABLED] = enabled }
    }

    suspend fun setAlertVolume(volume: Float) {
        context.dataStore.edit { it[ALERT_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAlertCooldownSec(seconds: Int) {
        context.dataStore.edit {
            it[ALERT_COOLDOWN_SEC] = seconds.coerceIn(AlertSettings.MIN_COOLDOWN_SEC, AlertSettings.MAX_COOLDOWN_SEC)
        }
    }

    suspend fun setDrowsinessSensitivity(value: Sensitivity) {
        context.dataStore.edit { it[DROWSINESS_SENSITIVITY] = value.name }
    }

    suspend fun setDistractionSensitivity(value: Sensitivity) {
        context.dataStore.edit { it[DISTRACTION_SENSITIVITY] = value.name }
    }

    suspend fun setShowCameraPreview(show: Boolean) {
        context.dataStore.edit { it[SHOW_PREVIEW] = show }
    }

    suspend fun setShowLandmarks(show: Boolean) {
        context.dataStore.edit { it[SHOW_LANDMARKS] = show }
    }

    suspend fun setPipEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PIP_ENABLED] = enabled }
    }

    suspend fun setValidationMode(enabled: Boolean) {
        context.dataStore.edit { it[VALIDATION_MODE] = enabled }
    }

    suspend fun setDimScreen(enabled: Boolean) {
        context.dataStore.edit { it[DIM_SCREEN] = enabled }
    }

    suspend fun setOnlyWhenDriving(enabled: Boolean) {
        context.dataStore.edit { it[ONLY_WHEN_DRIVING] = enabled }
    }

    suspend fun setUseGpu(use: Boolean) {
        context.dataStore.edit { it[USE_GPU] = use }
    }

    suspend fun setSaveHistory(save: Boolean) {
        context.dataStore.edit { it[SAVE_HISTORY] = save }
    }

    private fun String?.toSensitivity(default: Sensitivity): Sensitivity =
        this?.let { name -> Sensitivity.entries.firstOrNull { it.name == name } } ?: default

    private companion object {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val ALARM_TONE_ENABLED = booleanPreferencesKey("alarm_tone_enabled")
        val ALERT_VOLUME = floatPreferencesKey("alert_volume")
        val DROWSINESS_SENSITIVITY = stringPreferencesKey("drowsiness_sensitivity")
        val DISTRACTION_SENSITIVITY = stringPreferencesKey("distraction_sensitivity")
        val SHOW_PREVIEW = booleanPreferencesKey("show_camera_preview")
        val SHOW_LANDMARKS = booleanPreferencesKey("show_landmarks")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val USE_GPU = booleanPreferencesKey("use_gpu")
        val ONLY_WHEN_DRIVING = booleanPreferencesKey("only_when_driving")
        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val DIM_SCREEN = booleanPreferencesKey("dim_screen")
        val VALIDATION_MODE = booleanPreferencesKey("validation_mode")
        val ALERT_COOLDOWN_SEC = intPreferencesKey("alert_cooldown_sec")
    }
}
