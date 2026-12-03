package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.EyeConfig
import com.drivesense.ai.domain.model.EyeMetrics
import com.drivesense.ai.domain.model.EyeState
import com.drivesense.ai.domain.model.Landmark

/**
 * Eye Aspect Ratio (Soukupova and Cech, 2016): EAR = (|p2-p6| + |p3-p5|) / (2 |p1-p4|).
 * Tracks how long the eyes stay closed and separates blinks from long closures.
 * A single closed frame is never a verdict; drowsiness is judged over a window in Phase 4.
 */
class EyeTrackingAnalyzer(private val config: EyeConfig = EyeConfig()) {

    private var closedSinceMs = NOT_CLOSED
    private var longCounted = false
    private var blinkCount = 0
    private var longClosureCount = 0

    private val calibrationSamples = ArrayList<Float>()
    private var calibrated = config.calibrationFrames <= 0
    private var threshold = config.earClosedThreshold

    fun analyze(landmarks: List<Landmark>, width: Int, height: Int, timestampMs: Long): EyeMetrics {
        val left = ear(landmarks, LandmarkIndices.LEFT_EYE, width, height)
        val right = ear(landmarks, LandmarkIndices.RIGHT_EYE, width, height)
        val avg = (left + right) / 2f

        if (!calibrated) {
            // Learn the driver's natural open-eye EAR. The 75th percentile ignores blinks during this period.
            calibrationSamples += avg
            if (calibrationSamples.size >= config.calibrationFrames) {
                val sorted = calibrationSamples.sorted()
                val baseline = sorted[(sorted.size * 3 / 4).coerceAtMost(sorted.size - 1)]
                threshold = (baseline * config.closedRatio).coerceIn(config.minThreshold, config.maxThreshold)
                calibrated = true
            }
            return EyeMetrics(left, right, avg, EyeState.OPEN, 0L, blinkCount, longClosureCount, threshold, calibrating = true)
        }

        val closed = if (closedSinceMs != NOT_CLOSED) avg < threshold * (1f + config.reopenMarginRatio)
        else avg < threshold

        var duration = 0L
        if (closed) {
            if (closedSinceMs == NOT_CLOSED) closedSinceMs = timestampMs
            duration = timestampMs - closedSinceMs
            if (!longCounted && duration >= config.longClosureMs) {
                longClosureCount++
                longCounted = true
            }
        } else if (closedSinceMs != NOT_CLOSED) {
            val finished = timestampMs - closedSinceMs
            if (finished in config.minBlinkMs..config.maxBlinkMs) blinkCount++
            closedSinceMs = NOT_CLOSED
            longCounted = false
        }

        return EyeMetrics(
            leftEar = left,
            rightEar = right,
            ear = avg,
            state = if (closed) EyeState.CLOSED else EyeState.OPEN,
            closureDurationMs = duration,
            blinkCount = blinkCount,
            longClosureCount = longClosureCount,
            closedThreshold = threshold,
        )
    }

    /** Learn the driver's baseline again (new seating position, glasses on or off). Counters are kept. */
    fun recalibrate() {
        if (config.calibrationFrames <= 0) return
        calibrationSamples.clear()
        calibrated = false
        closedSinceMs = NOT_CLOSED
        longCounted = false
    }

    /** Called when the face is lost: a lost face is not an eye closure. Counters are kept. */
    fun onFaceLost() {
        closedSinceMs = NOT_CLOSED
        longCounted = false
    }

    internal fun ear(l: List<Landmark>, idx: IntArray, w: Int, h: Int): Float {
        val horizontal = pixelDistance(l[idx[0]], l[idx[3]], w, h)
        if (horizontal < 1e-3f) return 0f
        val vertical = pixelDistance(l[idx[1]], l[idx[5]], w, h) + pixelDistance(l[idx[2]], l[idx[4]], w, h)
        return vertical / (2f * horizontal)
    }

    private companion object {
        const val NOT_CLOSED = -1L
    }
}
