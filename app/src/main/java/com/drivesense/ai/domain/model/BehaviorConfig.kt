package com.drivesense.ai.domain.model

enum class Sensitivity { LOW, MEDIUM, HIGH }

data class DrowsinessConfig(
    /** Sliding window for PERCLOS and repeated long closures. */
    val windowMs: Long = 60_000,
    /** Window length assumed before enough data exists, so a few early frames cannot give a huge PERCLOS. */
    val minCoverageMs: Long = 15_000,
    /** Closures up to this long are normal blinks: they never count toward drowsiness or the risk score. */
    val blinkMaxMs: Long = 500,
    val moderateClosureMs: Long = 800,
    val longClosureMs: Long = 1500,
    val repeatedLongClosures: Int = 2,
    val perclosModerate: Float = 0.15f,
    val perclosHigh: Float = 0.30f,
    /** Minimum gap between two drowsiness events, so one episode is never counted twice. */
    val eventGapMs: Long = 5_000,
)

data class YawnConfig(
    /** A mouth held wide open at least this long is counted as an estimated yawning event. */
    val minDurationMs: Long = 1200,
    val windowMs: Long = 600_000,
    val repeatedYawns: Int = 3,
)

data class DistractionConfig(
    val attentionMs: Long = 1000,
    val distractionMs: Long = 2000,
    val severeMs: Long = 4000,
    /** Forward-facing time needed before a look-away episode is considered over (absorbs landmark jitter). */
    val returnGraceMs: Long = 300,
    val faceLostMs: Long = 5000,
    val windowMs: Long = 300_000,
    val repeatedDistractions: Int = 3,
)

/** Prototype weights and thresholds for the risk indicator. This is not a medically validated score. */
data class RiskConfig(
    val eyeWeight: Float = 0.5f,
    val distractionWeight: Float = 0.3f,
    val yawnWeight: Float = 0.2f,
    val attentionScore: Int = 20,
    val warningScore: Int = 40,
    val highRiskScore: Int = 65,
    val riseTauSec: Float = 1f,
    val fallTauSec: Float = 6f,
)

data class BehaviorConfig(
    val drowsiness: DrowsinessConfig = DrowsinessConfig(),
    val yawn: YawnConfig = YawnConfig(),
    val distraction: DistractionConfig = DistractionConfig(),
    val risk: RiskConfig = RiskConfig(),
) {
    companion object {
        /** Higher sensitivity means shorter time thresholds. Wired to Settings in Phase 8. */
        fun forSensitivity(drowsiness: Sensitivity, distraction: Sensitivity): BehaviorConfig {
            fun scale(s: Sensitivity) = when (s) {
                Sensitivity.LOW -> 1.5f
                Sensitivity.MEDIUM -> 1f
                Sensitivity.HIGH -> 0.7f
            }
            val d = scale(drowsiness)
            val s = scale(distraction)
            val dc = DrowsinessConfig()
            val sc = DistractionConfig()
            return BehaviorConfig(
                drowsiness = dc.copy(
                    moderateClosureMs = (dc.moderateClosureMs * d).toLong(),
                    longClosureMs = (dc.longClosureMs * d).toLong(),
                ),
                distraction = sc.copy(
                    attentionMs = (sc.attentionMs * s).toLong(),
                    distractionMs = (sc.distractionMs * s).toLong(),
                    severeMs = (sc.severeMs * s).toLong(),
                ),
            )
        }
    }
}
