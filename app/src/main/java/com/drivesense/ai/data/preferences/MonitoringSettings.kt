package com.drivesense.ai.data.preferences

import com.drivesense.ai.domain.model.Sensitivity

/** Changes apply from the next monitoring session, except the two display switches which apply live. */
data class MonitoringSettings(
    val drowsinessSensitivity: Sensitivity = Sensitivity.MEDIUM,
    val distractionSensitivity: Sensitivity = Sensitivity.MEDIUM,
    val showCameraPreview: Boolean = true,
    val showLandmarks: Boolean = true,
    /** When off, finished sessions are not written to the database. */
    val saveHistory: Boolean = true,
    /** Experimental. Applies from the next session. */
    val useGpu: Boolean = false,
    /** Pause alerts while parked, using GPS speed. Needs location permission. */
    val onlyWhenDriving: Boolean = false,
    /** Keep monitoring in a small floating window when the driver leaves the app. */
    val pipEnabled: Boolean = true,
    /** Lower the screen brightness while monitoring, to save battery and heat on long drives. */
    val dimScreen: Boolean = false,
    /** Adds label buttons to the monitoring screen and a validation report to the trip summary. */
    val validationMode: Boolean = false,
)
