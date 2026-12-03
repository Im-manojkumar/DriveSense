package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.BehaviorConfig
import com.drivesense.ai.domain.model.DistractionAssessment
import com.drivesense.ai.domain.model.DistractionLevel
import com.drivesense.ai.domain.model.DrowsinessAssessment
import com.drivesense.ai.domain.model.DrowsinessLevel
import com.drivesense.ai.domain.model.RiskAssessment
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.YawnAssessment
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Rule-based driver risk indicator, 0..100. PROTOTYPE: weights and thresholds are hand-chosen and the score is
 * not a medically validated fatigue or safety measure.
 *
 * Anti double-counting: each behaviour group (eyes, yawning, distraction) contributes through ONE factor, the
 * strongest of its own signals, never the sum of overlapping signals. The score rises quickly and decays slowly.
 * The risk level is the higher of the score-based level and an indicator-based level.
 */
class DriverRiskAnalyzer(private val config: BehaviorConfig = BehaviorConfig()) {

    private var smoothed = 0f

    fun update(
        dtMs: Long,
        drowsiness: DrowsinessAssessment,
        yawn: YawnAssessment,
        distraction: DistractionAssessment,
    ): RiskAssessment {
        val d = config.drowsiness
        val y = config.yawn
        val s = config.distraction
        val r = config.risk

        val eye = maxOf(
            // The ramp starts after blink length, so a normal blink adds nothing to the score.
            ratio((drowsiness.currentClosureMs - d.blinkMaxMs).toFloat(), (d.longClosureMs - d.blinkMaxMs).toFloat()),
            ratio(drowsiness.perclos, d.perclosHigh),
            ratio(drowsiness.longClosuresInWindow.toFloat(), d.repeatedLongClosures.toFloat()),
        )
        val yawnFactor = max(
            if (yawn.isYawning) 60f else 0f,
            ratio(yawn.yawnsInWindow.toFloat(), y.repeatedYawns.toFloat()),
        )
        val distractionFactor = maxOf(
            ratio(distraction.lookingAwayMs.toFloat(), s.severeMs.toFloat()),
            ratio(distraction.distractionsInWindow.toFloat(), s.repeatedDistractions.toFloat()) * 0.6f,
            if (distraction.faceNotVisible) 40f else 0f,
        )

        val instant = r.eyeWeight * eye + r.yawnWeight * yawnFactor + r.distractionWeight * distractionFactor
        val tau = if (instant > smoothed) r.riseTauSec else r.fallTauSec
        val alpha = 1f - exp(-(dtMs / 1000f) / tau)
        smoothed += alpha * (instant - smoothed)

        val scoreLevel = when {
            smoothed >= r.highRiskScore -> RiskLevel.HIGH_RISK
            smoothed >= r.warningScore -> RiskLevel.WARNING
            smoothed >= r.attentionScore -> RiskLevel.ATTENTION
            else -> RiskLevel.SAFE
        }

        val drowsyHigh = drowsiness.level == DrowsinessLevel.HIGH
        val distractedSustained = distraction.level >= DistractionLevel.SUSTAINED
        val yawnRepeated = yawn.yawnsInWindow >= y.repeatedYawns
        val strong = (if (drowsyHigh) 1 else 0) + (if (distractedSustained) 1 else 0)
        val total = strong + (if (yawnRepeated) 1 else 0)

        val indicatorLevel = when {
            total >= 2 || drowsiness.currentClosureMs >= 2 * d.longClosureMs -> RiskLevel.HIGH_RISK
            strong == 1 -> RiskLevel.WARNING
            yawnRepeated || yawn.isYawning || drowsiness.level == DrowsinessLevel.MODERATE ||
                distraction.level == DistractionLevel.MINOR || distraction.faceNotVisible -> RiskLevel.ATTENTION
            else -> RiskLevel.SAFE
        }

        val level = maxOf(scoreLevel, indicatorLevel)
        val floor = when (level) {
            RiskLevel.SAFE -> 0
            RiskLevel.ATTENTION -> r.attentionScore
            RiskLevel.WARNING -> r.warningScore
            RiskLevel.HIGH_RISK -> r.highRiskScore
        }
        val score = max(smoothed.roundToInt(), floor).coerceIn(0, 100)

        val reasons = buildList {
            if (drowsiness.currentClosureMs >= d.moderateClosureMs) add("Eyes closed %.1f s".format(drowsiness.currentClosureMs / 1000f))
            else if (drowsiness.level != DrowsinessLevel.LOW) add("Repeated or prolonged eye closure")
            if (distraction.level >= DistractionLevel.MINOR) add("Looking away %.1f s".format(distraction.lookingAwayMs / 1000f))
            if (yawn.isYawning) add("Estimated yawning")
            else if (yawnRepeated) add("Frequent yawning")
            if (distraction.faceNotVisible) add("Face not visible")
        }

        return RiskAssessment(score, level, eye.roundToInt(), yawnFactor.roundToInt(), distractionFactor.roundToInt(), reasons)
    }

    private fun ratio(value: Float, full: Float): Float =
        if (full <= 0f) 0f else (value / full).coerceIn(0f, 1f) * 100f
}
