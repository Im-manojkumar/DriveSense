package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.EyeConfig
import com.drivesense.ai.domain.model.EyeState
import com.drivesense.ai.domain.model.Landmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryAnalyzersTest {

    private val w = 100
    private val h = 100

    private fun blankFace(): MutableList<Landmark> = MutableList(468) { Landmark(0f, 0f, 0f) }

    /** Places an eye with horizontal width 0.2 and a vertical opening of [opening] (normalised units). */
    private fun setEye(face: MutableList<Landmark>, idx: IntArray, left: Float, opening: Float) {
        val cy = 0.5f
        face[idx[0]] = Landmark(left, cy, 0f)
        face[idx[3]] = Landmark(left + 0.2f, cy, 0f)
        face[idx[1]] = Landmark(left + 0.05f, cy - opening / 2, 0f)
        face[idx[5]] = Landmark(left + 0.05f, cy + opening / 2, 0f)
        face[idx[2]] = Landmark(left + 0.15f, cy - opening / 2, 0f)
        face[idx[4]] = Landmark(left + 0.15f, cy + opening / 2, 0f)
    }

    private fun faceWithEyes(opening: Float): List<Landmark> {
        val f = blankFace()
        setEye(f, LandmarkIndices.RIGHT_EYE, 0.1f, opening)
        setEye(f, LandmarkIndices.LEFT_EYE, 0.6f, opening)
        return f
    }

    @Test
    fun earOpenEyeIsHalfForTenPercentOpeningOverTwentyPercentWidth() {
        // vertical 0.1*100 = 10 px each pair, horizontal 20 px -> (10+10)/(2*20) = 0.5
        val result = EyeTrackingAnalyzer(EyeConfig(calibrationFrames = 0)).analyze(faceWithEyes(0.1f), w, h, 0)
        assertEquals(0.5f, result.ear, 1e-4f)
        assertEquals(EyeState.OPEN, result.state)
    }

    @Test
    fun earClosedEyeIsBelowThreshold() {
        val result = EyeTrackingAnalyzer(EyeConfig(calibrationFrames = 0)).analyze(faceWithEyes(0.02f), w, h, 0)
        assertEquals(0.1f, result.ear, 1e-4f)
        assertEquals(EyeState.CLOSED, result.state)
    }

    @Test
    fun shortClosureCountsAsBlinkNotLongClosure() {
        val analyzer = EyeTrackingAnalyzer(EyeConfig(calibrationFrames = 0))
        analyzer.analyze(faceWithEyes(0.1f), w, h, 1000)
        analyzer.analyze(faceWithEyes(0.02f), w, h, 1100)
        val after = analyzer.analyze(faceWithEyes(0.1f), w, h, 1300) // closed for 200 ms
        assertEquals(1, after.blinkCount)
        assertEquals(0, after.longClosureCount)
    }

    @Test
    fun sustainedClosureCountsOnceAsLongClosureAndNotAsBlink() {
        val analyzer = EyeTrackingAnalyzer(EyeConfig(calibrationFrames = 0))
        var last = analyzer.analyze(faceWithEyes(0.02f), w, h, 2000)
        for (t in 2100..3900 step 100) last = analyzer.analyze(faceWithEyes(0.02f), w, h, t.toLong())
        assertEquals(1, last.longClosureCount)
        assertEquals(1900L, last.closureDurationMs)
        val reopened = analyzer.analyze(faceWithEyes(0.1f), w, h, 4000)
        assertEquals(0, reopened.blinkCount)
        assertEquals(1, reopened.longClosureCount)
    }

    @Test
    fun calibrationAdaptsThresholdToNaturallyNarrowEyes() {
        // This driver's relaxed-open EAR is 0.20, below the old fixed 0.21 cutoff that would call them closed.
        val analyzer = EyeTrackingAnalyzer(EyeConfig(calibrationFrames = 10))
        repeat(10) {
            val m = analyzer.analyze(faceWithEyes(0.04f), w, h, it * 100L)
            assertEquals(EyeState.OPEN, m.state)
            assertTrue(m.calibrating)
        }
        val open = analyzer.analyze(faceWithEyes(0.04f), w, h, 1000)
        assertEquals(EyeState.OPEN, open.state)
        assertEquals(0.144f, open.closedThreshold, 1e-3f)
        val closed = analyzer.analyze(faceWithEyes(0.02f), w, h, 1100) // EAR 0.10
        assertEquals(EyeState.CLOSED, closed.state)
    }

    @Test
    fun narrowEyesAreNotTreatedAsClosedForeverWithoutCalibrationDisabled() {
        val analyzer = EyeTrackingAnalyzer(EyeConfig(calibrationFrames = 10))
        repeat(10) { analyzer.analyze(faceWithEyes(0.04f), w, h, it * 100L) }
        var last = analyzer.analyze(faceWithEyes(0.04f), w, h, 1000)
        for (t in 1100..4000 step 100) last = analyzer.analyze(faceWithEyes(0.04f), w, h, t.toLong())
        assertEquals(0L, last.closureDurationMs)
        assertEquals(0, last.longClosureCount)
    }

    @Test
    fun marOpenMouthExceedsThresholdAndClosedMouthDoesNot() {
        fun mouth(opening: Float): List<Landmark> {
            val f = blankFace()
            f[LandmarkIndices.MOUTH_LEFT_CORNER] = Landmark(0.3f, 0.7f, 0f)
            f[LandmarkIndices.MOUTH_RIGHT_CORNER] = Landmark(0.7f, 0.7f, 0f) // width 40 px
            for ((i, pair) in LandmarkIndices.MOUTH_VERTICAL_PAIRS.withIndex()) {
                val x = 0.4f + 0.1f * i
                f[pair[0]] = Landmark(x, 0.7f - opening / 2, 0f)
                f[pair[1]] = Landmark(x, 0.7f + opening / 2, 0f)
            }
            return f
        }
        val detector = YawningDetector()
        val open = detector.analyze(mouth(0.3f), w, h, 0) // 30 px / 40 px = 0.75
        assertEquals(0.75f, open.mar, 1e-4f)
        assertTrue(open.isOpen)
        val closed = detector.analyze(mouth(0.04f), w, h, 100) // 4 / 40 = 0.1
        assertEquals(0.1f, closed.mar, 1e-4f)
        assertEquals(false, closed.isOpen)
    }
}
