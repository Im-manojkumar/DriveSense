package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.GazeConfig
import com.drivesense.ai.domain.model.GazeEstimate
import com.drivesense.ai.domain.model.HeadDirection
import com.drivesense.ai.domain.model.HeadPose
import com.drivesense.ai.domain.model.HeadPoseConfig
import com.drivesense.ai.domain.model.Landmark

/**
 * Where the pupils point, from the iris landmarks.
 *
 * For each eye the iris centre is measured against the line between the eye corners: sideways as a fraction of the
 * half eye width, vertically as the offset from that line (also in half eye widths). Both eyes are averaged, then
 * compared with a baseline learned while the driver looks at the road, so the camera angle and each person's eye
 * shape drop out. The eyes-only angle is added to the head pose: a head turned left with the eyes turned back right
 * is still looking ahead, while a still head with eyes glancing sideways is off the road.
 *
 * Approximate and coarse at phone frame rates. Eyelids, glasses glare and closed eyes degrade it; with the eyes
 * closed only the head pose is used.
 */
class GazeAnalyzer(
    private val thresholds: HeadPoseConfig = HeadPoseConfig(),
    private val gain: GazeConfig = GazeConfig(),
) {
    private var count = 0
    private var sumH = 0f
    private var sumV = 0f
    private var baseH = 0f
    private var baseV = 0f

    private val isCalibrated: Boolean get() = count >= thresholds.calibrationFrames

    fun analyze(l: List<Landmark>, width: Int, height: Int, head: HeadPose, eyesOpen: Boolean): GazeEstimate {
        if (head.direction == HeadDirection.CALIBRATING) {
            return GazeEstimate(0f, 0f, head.yawDeg, head.pitchDeg, HeadDirection.CALIBRATING)
        }
        // Without iris landmarks, or with closed eyes, fall back to the head pose alone.
        if (l.size < LandmarkIndices.IRIS_LANDMARK_COUNT || !eyesOpen) {
            return GazeEstimate(0f, 0f, head.yawDeg, head.pitchDeg, head.direction)
        }

        val (h, v) = irisOffset(l, width, height)
        if (!isCalibrated) {
            count++
            sumH += h
            sumV += v
            if (isCalibrated) {
                baseH = sumH / count
                baseV = sumV / count
            }
            return GazeEstimate(0f, 0f, head.yawDeg, head.pitchDeg, HeadDirection.CALIBRATING)
        }

        // Iris toward image-right = the driver's left, the same sign as head yaw. Iris below the eye line = looking down.
        val eyeYaw = (h - baseH) * gain.yawGainDeg
        val eyePitch = -(v - baseV) * gain.pitchGainDeg
        val yaw = head.yawDeg + eyeYaw
        val pitch = head.pitchDeg + eyePitch
        val direction = when {
            yaw > thresholds.yawThresholdDeg -> HeadDirection.LEFT
            yaw < -thresholds.yawThresholdDeg -> HeadDirection.RIGHT
            pitch < -thresholds.pitchDownThresholdDeg -> HeadDirection.DOWN
            pitch > thresholds.pitchUpThresholdDeg -> HeadDirection.UP
            else -> HeadDirection.FORWARD
        }
        return GazeEstimate(eyeYaw, eyePitch, yaw, pitch, direction)
    }

    /** Restart baseline learning, for example when the phone or driver moves. */
    fun recalibrate() {
        count = 0
        sumH = 0f
        sumV = 0f
    }

    /** Average over both eyes of (horizontal, vertical) iris offset in half-eye-width units. */
    internal fun irisOffset(l: List<Landmark>, width: Int, height: Int): Pair<Float, Float> {
        val right = eyeOffset(
            l[LandmarkIndices.RIGHT_EYE_OUTER], l[LandmarkIndices.RIGHT_EYE_INNER], l[LandmarkIndices.RIGHT_IRIS_CENTER], width, height,
        )
        val left = eyeOffset(
            l[LandmarkIndices.LEFT_EYE_INNER], l[LandmarkIndices.LEFT_EYE_OUTER], l[LandmarkIndices.LEFT_IRIS_CENTER], width, height,
        )
        return Pair((right.first + left.first) / 2f, (right.second + left.second) / 2f)
    }

    /** [imageLeft] and [imageRight] are the eye corners ordered left to right in the image. */
    private fun eyeOffset(imageLeft: Landmark, imageRight: Landmark, iris: Landmark, width: Int, height: Int): Pair<Float, Float> {
        val halfWidthPx = (imageRight.x - imageLeft.x) * width / 2f
        if (halfWidthPx < 1e-3f) return Pair(0f, 0f)
        val centerX = (imageLeft.x + imageRight.x) / 2f
        val centerY = (imageLeft.y + imageRight.y) / 2f
        val horizontal = (iris.x - centerX) * width / halfWidthPx
        val vertical = (iris.y - centerY) * height / halfWidthPx
        return Pair(horizontal, vertical)
    }
}
