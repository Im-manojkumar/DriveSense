package com.drivesense.ai.domain.model

enum class RiskLevel { SAFE, ATTENTION, WARNING, HIGH_RISK }

enum class DrowsinessLevel { LOW, MODERATE, HIGH }

enum class DistractionLevel { NONE, MINOR, SUSTAINED, SEVERE }

enum class DriverStatus { WAITING, ATTENTIVE, DROWSY, DISTRACTED, YAWNING, FACE_NOT_VISIBLE }

enum class SafetyEventType { DROWSINESS, YAWNING, DISTRACTION, FACE_NOT_VISIBLE }

/** A discrete, counted-once event. [timeMillis] is wall-clock time for the trip timeline. */
data class SafetyEvent(
    val type: SafetyEventType,
    val level: RiskLevel,
    val timeMillis: Long,
    val detail: String,
)

data class DrowsinessAssessment(
    val level: DrowsinessLevel,
    /** Fraction of the recent window spent with eyes closed (PERCLOS-style). */
    val perclos: Float,
    val longClosuresInWindow: Int,
    val currentClosureMs: Long,
    val newEvent: Boolean,
)

data class YawnAssessment(
    val isYawning: Boolean,
    val yawnsInWindow: Int,
    val totalYawns: Int,
    val newEvent: Boolean,
)

data class DistractionAssessment(
    val level: DistractionLevel,
    val lookingAwayMs: Long,
    val distractionsInWindow: Int,
    val faceNotVisible: Boolean,
    val newDistractionEvent: Boolean,
    val newFaceLostEvent: Boolean,
)

/** Factors are 0..100 per behaviour group before weighting. */
data class RiskAssessment(
    val score: Int,
    val level: RiskLevel,
    val eyeFactor: Int,
    val yawnFactor: Int,
    val distractionFactor: Int,
    val reasons: List<String>,
)

data class DriverAssessment(
    val status: DriverStatus,
    val risk: RiskAssessment,
    val drowsiness: DrowsinessAssessment,
    val yawn: YawnAssessment,
    val distraction: DistractionAssessment,
    val newEvents: List<SafetyEvent>,
)

/** Everything produced for one camera frame. */
data class FrameResult(val face: FaceAnalysis, val assessment: DriverAssessment)
