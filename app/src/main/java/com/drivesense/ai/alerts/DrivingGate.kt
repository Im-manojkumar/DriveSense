package com.drivesense.ai.alerts

/**
 * Decides whether alerts may fire when "pause alerts when parked" is on.
 *
 * Alerts are paused only when there is a recent GPS fix AND the vehicle has not moved faster than about 10 km/h for
 * two minutes. Stopping at a red light therefore never silences a warning. With no recent fix (no GPS, indoors,
 * permission missing) the gate stays open: missing data must never switch a warning off.
 */
class DrivingGate(
    private val movingSpeedMps: Float = 2.8f,
    private val recentMovementMs: Long = 120_000,
    private val fixTimeoutMs: Long = 15_000,
) {
    private var lastFixAtMs = NEVER
    private var lastMovingAtMs = NEVER

    fun onSpeed(speedMps: Float, nowMs: Long) {
        lastFixAtMs = nowMs
        if (speedMps >= movingSpeedMps) lastMovingAtMs = nowMs
    }

    fun allowsAlerts(nowMs: Long): Boolean {
        val hasFix = lastFixAtMs != NEVER && nowMs - lastFixAtMs < fixTimeoutMs
        if (!hasFix) return true
        return lastMovingAtMs != NEVER && nowMs - lastMovingAtMs < recentMovementMs
    }

    fun reset() {
        lastFixAtMs = NEVER
        lastMovingAtMs = NEVER
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE
    }
}
