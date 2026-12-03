package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.MouthMetrics
import com.drivesense.ai.domain.model.YawnAssessment
import com.drivesense.ai.domain.model.YawnConfig

/**
 * Counts "estimated yawning events": the mouth held wide open for at least [YawnConfig.minDurationMs].
 * Short openings (talking, singing) are ignored. This is an estimate, not proof of a yawn.
 */
class YawnEventTracker(private val cfg: YawnConfig = YawnConfig()) {

    private val yawns = ArrayDeque<Long>()
    private var episodeCounted = false
    private var total = 0

    fun update(ts: Long, mouth: MouthMetrics?): YawnAssessment {
        var newEvent = false
        val yawningNow = mouth != null && mouth.isOpen && mouth.openDurationMs >= cfg.minDurationMs
        if (mouth == null || !mouth.isOpen) {
            episodeCounted = false
        } else if (yawningNow && !episodeCounted) {
            episodeCounted = true
            yawns.addLast(ts)
            total++
            newEvent = true
        }
        while (yawns.isNotEmpty() && yawns.first() < ts - cfg.windowMs) yawns.removeFirst()
        return YawnAssessment(yawningNow, yawns.size, total, newEvent)
    }
}
