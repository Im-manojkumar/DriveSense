package com.drivesense.ai.data.preferences

/** [volume] is 0..1 and scales the speech relative to the phone's media volume. */
data class AlertSettings(
    val voiceEnabled: Boolean = true,
    val volume: Float = 0.8f,
    val cooldownSec: Int = 10,
    /** Short buzz for warnings, long pattern for severe ones. */
    val vibrationEnabled: Boolean = true,
    /** Loud tone on the alarm volume for severe warnings (high risk or repeated drowsiness). */
    val alarmToneEnabled: Boolean = true,
) {
    companion object {
        const val MIN_COOLDOWN_SEC = 5
        const val MAX_COOLDOWN_SEC = 60
    }
}
