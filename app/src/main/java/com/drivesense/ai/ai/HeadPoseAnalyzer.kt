package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.HeadDirection
import com.drivesense.ai.domain.model.HeadPose
import com.drivesense.ai.domain.model.HeadPoseConfig
import com.drivesense.ai.domain.model.Landmark
import kotlin.math.PI
import kotlin.math.asin

/**
 * Landmark-geometry head pose (no solvePnP, no camera intrinsics):
 *  - yaw from where the nose tip sits between the two cheek edges,
 *  - pitch from where the nose tip sits between the eye line and the chin.
 * Both are measured relative to a baseline averaged over the first face-present frames, so the
 * driver should look at the road when monitoring starts. Angles are approximate; thresholds
 * are tuned on device. A solvePnP/transformation-matrix version can replace this class later.
 */
class HeadPoseAnalyzer(private val config: HeadPoseConfig = HeadPoseConfig()) {

    private var calibrationCount = 0
    private var yawSum = 0f
    private var pitchSum = 0f
    private var baseYaw = 0.5f
    private var basePitch = 0.5f

    val isCalibrated: Boolean get() = calibrationCount >= config.calibrationFrames

    fun analyze(landmarks: List<Landmark>): HeadPose {
        val nose = landmarks[LandmarkIndices.NOSE_TIP]
        val edgeA = landmarks[LandmarkIndices.FACE_EDGE_A]
        val edgeB = landmarks[LandmarkIndices.FACE_EDGE_B]
        val chin = landmarks[LandmarkIndices.CHIN]
        val eyeLineY = (landmarks[LandmarkIndices.RIGHT_EYE_OUTER].y + landmarks[LandmarkIndices.LEFT_EYE_OUTER].y) / 2f

        val faceWidth = edgeB.x - edgeA.x
        val faceHeight = chin.y - eyeLineY
        if (faceWidth < 1e-4f || faceHeight < 1e-4f) return HeadPose(0f, 0f, HeadDirection.CALIBRATING)

        val yawRatio = (nose.x - edgeA.x) / faceWidth
        val pitchRatio = (nose.y - eyeLineY) / faceHeight

        if (!isCalibrated) {
            calibrationCount++
            yawSum += yawRatio
            pitchSum += pitchRatio
            if (isCalibrated) {
                baseYaw = yawSum / calibrationCount
                basePitch = pitchSum / calibrationCount
            }
            return HeadPose(0f, 0f, HeadDirection.CALIBRATING)
        }

        // The camera image is not mirrored: nose moving toward image-right = driver turning to their left.
        val yaw = toDegrees(2f * (yawRatio - baseYaw))
        val pitch = -toDegrees(PITCH_GAIN * (pitchRatio - basePitch)) // nose lower on face = looking down

        val direction = when {
            yaw > config.yawThresholdDeg -> HeadDirection.LEFT
            yaw < -config.yawThresholdDeg -> HeadDirection.RIGHT
            pitch < -config.pitchDownThresholdDeg -> HeadDirection.DOWN
            pitch > config.pitchUpThresholdDeg -> HeadDirection.UP
            else -> HeadDirection.FORWARD
        }
        return HeadPose(yaw, pitch, direction)
    }

    /** Restart baseline learning (for example when the driver changes seating position). */
    fun recalibrate() {
        calibrationCount = 0
        yawSum = 0f
        pitchSum = 0f
    }

    private fun toDegrees(normalized: Float): Float =
        (asin(normalized.coerceIn(-1f, 1f)) * 180f / PI.toFloat())

    private companion object {
        const val PITCH_GAIN = 3f
    }
}
