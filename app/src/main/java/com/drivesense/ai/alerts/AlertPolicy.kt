package com.drivesense.ai.alerts

import com.drivesense.ai.domain.model.RiskLevel

/**
 * Decides whether an alert may be issued now. Alerts are limited by a cooldown so nothing repeats every frame.
 * A more severe alert than the previous one may break the cooldown, but never sooner than [MIN_GAP_MS].
 */
class AlertPolicy {
    private var lastAlertAtMs = Long.MIN_VALUE / 2
    private var lastLevel = RiskLevel.SAFE

    fun tryAcquire(level: RiskLevel, nowMs: Long, cooldownMs: Long): Boolean {
        val since = nowMs - lastAlertAtMs
        val allowed = since >= cooldownMs || (level > lastLevel && since >= MIN_GAP_MS)
        if (allowed) {
            lastAlertAtMs = nowMs
            lastLevel = level
        }
        return allowed
    }

    companion object {
        const val MIN_GAP_MS = 3_000L
    }
}
