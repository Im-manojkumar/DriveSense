package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.BehaviorConfig
import com.drivesense.ai.domain.model.Sensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BehaviorConfigTest {

    @Test
    fun higherSensitivityMeansShorterThresholds() {
        val low = BehaviorConfig.forSensitivity(Sensitivity.LOW, Sensitivity.LOW)
        val med = BehaviorConfig.forSensitivity(Sensitivity.MEDIUM, Sensitivity.MEDIUM)
        val high = BehaviorConfig.forSensitivity(Sensitivity.HIGH, Sensitivity.HIGH)
        assertTrue(high.drowsiness.longClosureMs < med.drowsiness.longClosureMs)
        assertTrue(med.drowsiness.longClosureMs < low.drowsiness.longClosureMs)
        assertTrue(high.distraction.distractionMs < med.distraction.distractionMs)
        assertTrue(med.distraction.distractionMs < low.distraction.distractionMs)
    }

    @Test
    fun mediumMatchesDefaults() {
        val med = BehaviorConfig.forSensitivity(Sensitivity.MEDIUM, Sensitivity.MEDIUM)
        assertEquals(BehaviorConfig().drowsiness.longClosureMs, med.drowsiness.longClosureMs)
        assertEquals(BehaviorConfig().distraction.distractionMs, med.distraction.distractionMs)
    }

    @Test
    fun highSensitivityDetectsAClosureThatMediumIgnores() {
        // 1.2 s closure: above the HIGH threshold (1.05 s), below MEDIUM (1.5 s).
        fun events(config: BehaviorConfig): Int {
            val engine = DriverBehaviorEngine(config, wallClockMs = { 0L })
            var count = 0
            var closedSince = -1L
            for (i in 1..40) {
                val ts = i * 100L
                val closed = i > 20 && i <= 33
                if (closed && closedSince < 0) closedSince = ts
                if (!closed) closedSince = -1
                val eyes = com.drivesense.ai.domain.model.EyeMetrics(
                    0f, 0f, if (closed) 0.1f else 0.3f,
                    if (closed) com.drivesense.ai.domain.model.EyeState.CLOSED else com.drivesense.ai.domain.model.EyeState.OPEN,
                    if (closed) ts - closedSince else 0L, 0, 0,
                )
                val face = com.drivesense.ai.domain.model.FaceAnalysis(
                    ts, true, true, emptyList(), eyes, null,
                    com.drivesense.ai.domain.model.HeadPose(0f, 0f, com.drivesense.ai.domain.model.HeadDirection.FORWARD),
                    480, 640, 10f,
                )
                count += engine.update(face).newEvents.count { it.type == com.drivesense.ai.domain.model.SafetyEventType.DROWSINESS }
            }
            return count
        }
        assertEquals(1, events(BehaviorConfig.forSensitivity(Sensitivity.HIGH, Sensitivity.MEDIUM)))
        assertEquals(0, events(BehaviorConfig.forSensitivity(Sensitivity.MEDIUM, Sensitivity.MEDIUM)))
    }
}
