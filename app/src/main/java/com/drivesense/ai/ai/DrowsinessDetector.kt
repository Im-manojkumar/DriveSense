package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.DrowsinessAssessment
import com.drivesense.ai.domain.model.DrowsinessConfig
import com.drivesense.ai.domain.model.DrowsinessLevel
import com.drivesense.ai.domain.model.EyeMetrics
import com.drivesense.ai.domain.model.EyeState
import kotlin.math.max

/**
 * Temporal drowsiness analysis over a sliding window. A blink never raises the level; it takes a closure of
 * [DrowsinessConfig.longClosureMs], repeated long closures, or a high share of closed-eye time (PERCLOS).
 * Each closure episode is counted once, and two events are never closer than [DrowsinessConfig.eventGapMs].
 */
class DrowsinessDetector(private val cfg: DrowsinessConfig = DrowsinessConfig()) {

    private class Sample(val ts: Long, val dtMs: Long, val closed: Boolean)

    private val samples = ArrayDeque<Sample>()
    private val longClosures = ArrayDeque<Long>()
    private var episodeCounted = false
    private var lastEventTs = Long.MIN_VALUE / 2
    private var previousLevel = DrowsinessLevel.LOW

    fun update(ts: Long, dtMs: Long, eyes: EyeMetrics?): DrowsinessAssessment {
        var closure = 0L
        var newLongClosure = false

        if (eyes != null) {
            val closed = eyes.state == EyeState.CLOSED
            // Only closures longer than a blink count toward the closed-eye share (PERCLOS).
            samples.addLast(Sample(ts, dtMs, closed && eyes.closureDurationMs > cfg.blinkMaxMs))
            if (closed) {
                closure = eyes.closureDurationMs
                if (!episodeCounted && closure >= cfg.longClosureMs) {
                    episodeCounted = true
                    longClosures.addLast(ts)
                    newLongClosure = true
                }
            } else {
                episodeCounted = false
            }
        } else {
            episodeCounted = false // a lost face is not a closure
        }

        while (samples.isNotEmpty() && samples.first().ts < ts - cfg.windowMs) samples.removeFirst()
        while (longClosures.isNotEmpty() && longClosures.first() < ts - cfg.windowMs) longClosures.removeFirst()

        val closedMs = samples.filter { it.closed }.sumOf { it.dtMs }
        val coveredMs = samples.sumOf { it.dtMs }
        val perclos = closedMs.toFloat() / max(coveredMs, cfg.minCoverageMs).toFloat()

        val level = when {
            closure >= cfg.longClosureMs ||
                longClosures.size >= cfg.repeatedLongClosures ||
                perclos >= cfg.perclosHigh -> DrowsinessLevel.HIGH
            closure >= cfg.moderateClosureMs ||
                longClosures.isNotEmpty() ||
                perclos >= cfg.perclosModerate -> DrowsinessLevel.MODERATE
            else -> DrowsinessLevel.LOW
        }

        val enteredHigh = level == DrowsinessLevel.HIGH && previousLevel != DrowsinessLevel.HIGH
        previousLevel = level
        val newEvent = (newLongClosure || enteredHigh) && ts - lastEventTs >= cfg.eventGapMs
        if (newEvent) lastEventTs = ts

        return DrowsinessAssessment(level, perclos, longClosures.size, closure, newEvent)
    }
}
