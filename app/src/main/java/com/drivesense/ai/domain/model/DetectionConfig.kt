package com.drivesense.ai.domain.model

/** Starting values for a typical face and a dashboard-mounted phone. Tune on device; Settings exposes them in Phase 8. */
data class EyeConfig(
    val earClosedThreshold: Float = 0.21f,
    val minBlinkMs: Long = 50,
    val maxBlinkMs: Long = 500,
    val longClosureMs: Long = 1500,
    /** Eyes count as reopened only above threshold * (1 + ratio), so noisy frames do not split one closure. */
    val reopenMarginRatio: Float = 0.1f,
    /**
     * Face-present frames used to learn this driver's natural open-eye EAR. After that the closed threshold is
     * [closedRatio] times that baseline (clamped), and [earClosedThreshold] is only used when this is 0.
     */
    val calibrationFrames: Int = 45,
    val closedRatio: Float = 0.72f,
    val minThreshold: Float = 0.10f,
    val maxThreshold: Float = 0.30f,
)

data class MouthConfig(
    val marOpenThreshold: Float = 0.40f,
    /** Once open, the mouth stays open until MAR falls below threshold * this ratio. */
    val marCloseRatio: Float = 0.8f,
)

/** Eye-in-socket to angle conversion. Approximate; the camera cannot measure true gaze angles. */
data class GazeConfig(
    /** Degrees of gaze yaw per unit of iris offset (1.0 = iris at the eye corner). */
    val yawGainDeg: Float = 35f,
    val pitchGainDeg: Float = 50f,
)

data class HeadPoseConfig(
    val yawThresholdDeg: Float = 20f,
    val pitchDownThresholdDeg: Float = 15f,
    val pitchUpThresholdDeg: Float = 20f,
    /** Face-present frames averaged to learn the driver's neutral position. */
    val calibrationFrames: Int = 45,
)
