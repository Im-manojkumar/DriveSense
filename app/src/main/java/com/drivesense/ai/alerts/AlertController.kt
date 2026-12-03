package com.drivesense.ai.alerts

import com.drivesense.ai.data.preferences.AlertSettings
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType

/** An alert that was issued: shown on screen and, if voice is on and ready, spoken. */
data class AlertRecord(
    val event: SafetyEvent,
    val message: String,
    val spoken: Boolean,
    val vibrated: Boolean = false,
    val toneSounded: Boolean = false,
    /** True when repeated drowsiness replaced the normal message with a take-a-break suggestion. */
    val breakSuggested: Boolean = false,
)

/**
 * Turns safety events into alerts. Several events in one batch produce at most one alert (the most
 * urgent); events suppressed by the cooldown remain in the trip timeline but raise no alert.
 */
class AlertController(
    private val speaker: AlertSpeaker,
    private val policy: AlertPolicy = AlertPolicy(),
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000 },
    private val effects: AlertEffects? = null,
) {
    private val drowsinessAlerts = ArrayDeque<Long>()

    fun handle(events: List<SafetyEvent>, settings: AlertSettings): AlertRecord? {
        val ordered = events.sortedWith(
            compareByDescending<SafetyEvent> { it.level }.thenBy { it.type.priority() },
        )
        val cooldownMs = settings.cooldownSec * 1000L
        for (event in ordered) {
            val now = clockMs()
            if (!policy.tryAcquire(event.level, now, cooldownMs)) continue

            // Escalation: a high-risk event, or a second drowsiness alert within 3 minutes, is severe.
            // Three drowsiness alerts within 10 minutes replace the message with a break suggestion.
            var severe = event.level == RiskLevel.HIGH_RISK
            var breakSuggested = false
            if (event.type == SafetyEventType.DROWSINESS) {
                drowsinessAlerts.addLast(now)
                while (drowsinessAlerts.isNotEmpty() && now - drowsinessAlerts.first() > BREAK_WINDOW_MS) {
                    drowsinessAlerts.removeFirst()
                }
                if (drowsinessAlerts.count { now - it <= REPEAT_WINDOW_MS } >= 2) severe = true
                if (drowsinessAlerts.size >= BREAK_AFTER) breakSuggested = true
            }

            val message = if (breakSuggested) AlertMessages.BREAK else AlertMessages.spokenFor(event)
            val spoken = settings.voiceEnabled && speaker.isReady && speaker.speak(message, settings.volume)

            var vibrated = false
            var toneSounded = false
            if (effects != null) {
                if (settings.vibrationEnabled && event.level >= RiskLevel.WARNING) {
                    effects.vibrate(severe)
                    vibrated = true
                }
                if (settings.alarmToneEnabled && severe) {
                    effects.playAlarmTone()
                    toneSounded = true
                }
            }
            return AlertRecord(event, message, spoken, vibrated, toneSounded, breakSuggested)
        }
        return null
    }

    private companion object {
        const val REPEAT_WINDOW_MS = 3 * 60_000L
        const val BREAK_WINDOW_MS = 10 * 60_000L
        const val BREAK_AFTER = 3
    }

    private fun SafetyEventType.priority(): Int = when (this) {
        SafetyEventType.DROWSINESS -> 0
        SafetyEventType.DISTRACTION -> 1
        SafetyEventType.YAWNING -> 2
        SafetyEventType.FACE_NOT_VISIBLE -> 3
    }
}
