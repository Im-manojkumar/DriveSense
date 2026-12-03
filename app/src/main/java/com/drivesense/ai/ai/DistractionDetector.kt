package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.DistractionAssessment
import com.drivesense.ai.domain.model.DistractionConfig
import com.drivesense.ai.domain.model.DistractionLevel
import com.drivesense.ai.domain.model.HeadDirection

/**
 * Sustained look-away detection from the gaze direction (head and eyes). Small or brief head movements are ignored: an episode
 * must last [DistractionConfig.distractionMs], and brief returns to forward shorter than
 * [DistractionConfig.returnGraceMs] do not reset it. A missing face is reported separately, not as distraction.
 */
class DistractionDetector(private val cfg: DistractionConfig = DistractionConfig()) {

    private val episodes = ArrayDeque<Long>()
    private var awayStart = NONE
    private var lastAwayTs = NONE
    private var forwardSince = NONE
    private var episodeCounted = false
    private var faceLostStart = NONE
    private var faceLostCounted = false

    /** [direction] is where the driver is looking (head plus eyes), or null when no face is visible. */
    fun update(ts: Long, direction: HeadDirection?): DistractionAssessment {
        var newDistraction = false
        var newFaceLost = false

        if (direction == null) {
            if (faceLostStart == NONE) faceLostStart = ts
            awayStart = NONE; lastAwayTs = NONE; forwardSince = NONE; episodeCounted = false
        } else {
            faceLostStart = NONE
            faceLostCounted = false
            val away = direction != HeadDirection.FORWARD && direction != HeadDirection.CALIBRATING
            if (away) {
                if (awayStart == NONE) awayStart = ts
                lastAwayTs = ts
                forwardSince = NONE
            } else if (awayStart != NONE) {
                if (forwardSince == NONE) forwardSince = ts
                if (ts - forwardSince >= cfg.returnGraceMs) {
                    awayStart = NONE; lastAwayTs = NONE; forwardSince = NONE; episodeCounted = false
                }
            }
        }

        val awayMs = if (awayStart != NONE) lastAwayTs - awayStart else 0L
        if (awayMs >= cfg.distractionMs && !episodeCounted) {
            episodeCounted = true
            episodes.addLast(ts)
            newDistraction = true
        }
        while (episodes.isNotEmpty() && episodes.first() < ts - cfg.windowMs) episodes.removeFirst()

        val lostMs = if (faceLostStart != NONE) ts - faceLostStart else 0L
        val faceNotVisible = lostMs >= cfg.faceLostMs
        if (faceNotVisible && !faceLostCounted) {
            faceLostCounted = true
            newFaceLost = true
        }

        val level = when {
            awayMs >= cfg.severeMs -> DistractionLevel.SEVERE
            awayMs >= cfg.distractionMs -> DistractionLevel.SUSTAINED
            awayMs >= cfg.attentionMs -> DistractionLevel.MINOR
            else -> DistractionLevel.NONE
        }
        return DistractionAssessment(level, awayMs, episodes.size, faceNotVisible, newDistraction, newFaceLost)
    }

    private companion object {
        const val NONE = -1L
    }
}
