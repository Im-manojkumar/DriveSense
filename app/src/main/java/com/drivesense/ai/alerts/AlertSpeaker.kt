package com.drivesense.ai.alerts

/** Seam between alert logic and the speech engine, so the logic is unit-testable. */
interface AlertSpeaker {
    val isReady: Boolean

    /** Returns true when speech was actually started. */
    fun speak(text: String, volume: Float): Boolean
}
