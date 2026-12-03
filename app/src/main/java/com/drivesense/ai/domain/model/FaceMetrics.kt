package com.drivesense.ai.domain.model

/** Normalised landmark: x,y in 0..1 of the upright camera image (not mirrored), z is relative depth. */
data class Landmark(val x: Float, val y: Float, val z: Float)

enum class EyeState { OPEN, CLOSED }

/** How trustworthy this frame is for detection, judged from lighting and face size. */
enum class DetectionQuality { GOOD, LOW_LIGHT, TOO_BRIGHT, FACE_TOO_SMALL }

/** CALIBRATING: baseline head position is still being learned from the first frames. */
enum class HeadDirection { CALIBRATING, FORWARD, LEFT, RIGHT, UP, DOWN }

data class EyeMetrics(
    val leftEar: Float,
    val rightEar: Float,
    val ear: Float,
    val state: EyeState,
    /** How long the eyes have been continuously closed right now (0 while open). */
    val closureDurationMs: Long,
    /** Short closures (normal blinks) counted since monitoring started. */
    val blinkCount: Int,
    /** Closures that lasted at least the long-closure threshold, counted since start. */
    val longClosureCount: Int,
    /** EAR below this counts as closed for this driver (learned during calibration). */
    val closedThreshold: Float = 0f,
    /** True while the driver's natural open-eye EAR is still being learned. */
    val calibrating: Boolean = false,
)

data class MouthMetrics(
    val mar: Float,
    val isOpen: Boolean,
    val openDurationMs: Long,
    /** MAR above this counts as open (shown on screen so the threshold can be tuned). */
    val openThreshold: Float = 0f,
)

/** yawDeg > 0 means the driver turned to their own left; pitchDeg > 0 means looking up. Approximate. */
data class HeadPose(
    val yawDeg: Float,
    val pitchDeg: Float,
    val direction: HeadDirection,
)

/**
 * Where the driver is looking: head pose plus iris position inside the eyes.
 * [eyeYawDeg] and [eyePitchDeg] are the eyes-only part (positive yaw = the driver's left, positive pitch = up);
 * [yawDeg] and [pitchDeg] add the head pose. With the eyes closed only the head contributes.
 */
data class GazeEstimate(
    val eyeYawDeg: Float,
    val eyePitchDeg: Float,
    val yawDeg: Float,
    val pitchDeg: Float,
    val direction: HeadDirection,
)

/** One analysed frame. Per-frame values only; temporal judgement (drowsy, distracted) is Phase 4. */
data class FaceAnalysis(
    val timestampMs: Long,
    val faceDetected: Boolean,
    val faceFullyInFrame: Boolean,
    val landmarks: List<Landmark>,
    val eyes: EyeMetrics?,
    val mouth: MouthMetrics?,
    val head: HeadPose?,
    /** Size of the upright analysed image, used to map landmarks onto the preview. */
    val imageWidth: Int,
    val imageHeight: Int,
    val inferenceMs: Float,
    /** Smoothed mean brightness (0..255) of the face, or of the frame when no face is found. -1 = unknown. */
    val brightness: Float = -1f,
    val quality: DetectionQuality = DetectionQuality.GOOD,
    val gaze: GazeEstimate? = null,
)
