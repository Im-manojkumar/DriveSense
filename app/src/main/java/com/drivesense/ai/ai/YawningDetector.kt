package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.Landmark
import com.drivesense.ai.domain.model.MouthConfig
import com.drivesense.ai.domain.model.MouthMetrics

/**
 * Mouth Aspect Ratio on the inner lips: mean vertical opening / mouth width.
 * Reports MAR and how long the mouth has been continuously open.
 * Mouth opening alone is not a yawn (talking, singing); [YawnEventTracker] counts only sustained openings as
 * "estimated yawning events".
 */
class YawningDetector(private val config: MouthConfig = MouthConfig()) {

    private var openSinceMs = NOT_OPEN

    fun analyze(landmarks: List<Landmark>, width: Int, height: Int, timestampMs: Long): MouthMetrics {
        val mar = mar(landmarks, width, height)
        val open = if (openSinceMs != NOT_OPEN) mar > config.marOpenThreshold * config.marCloseRatio
        else mar > config.marOpenThreshold
        val duration = if (open) {
            if (openSinceMs == NOT_OPEN) openSinceMs = timestampMs
            timestampMs - openSinceMs
        } else {
            openSinceMs = NOT_OPEN
            0L
        }
        return MouthMetrics(mar = mar, isOpen = open, openDurationMs = duration, openThreshold = config.marOpenThreshold)
    }

    fun onFaceLost() {
        openSinceMs = NOT_OPEN
    }

    internal fun mar(l: List<Landmark>, w: Int, h: Int): Float {
        val width = pixelDistance(l[LandmarkIndices.MOUTH_LEFT_CORNER], l[LandmarkIndices.MOUTH_RIGHT_CORNER], w, h)
        if (width < 1e-3f) return 0f
        val pairs = LandmarkIndices.MOUTH_VERTICAL_PAIRS
        val vertical = pairs.sumOf { pixelDistance(l[it[0]], l[it[1]], w, h).toDouble() }.toFloat() / pairs.size
        return vertical / width
    }

    private companion object {
        const val NOT_OPEN = -1L
    }
}
