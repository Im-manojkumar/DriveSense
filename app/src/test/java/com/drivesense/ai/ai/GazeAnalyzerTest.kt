package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.GazeConfig
import com.drivesense.ai.domain.model.HeadDirection
import com.drivesense.ai.domain.model.HeadPose
import com.drivesense.ai.domain.model.HeadPoseConfig
import com.drivesense.ai.domain.model.Landmark
import org.junit.Assert.assertEquals
import org.junit.Test

class GazeAnalyzerTest {

    private val w = 100
    private val h = 100
    private val forwardHead = HeadPose(0f, 0f, HeadDirection.FORWARD)

    /** Eyes 0.2 wide (half width 0.1). The iris offset is in image fractions, so 0.06 = 0.6 of a half eye width. */
    private fun face(irisDx: Float = 0f, irisDy: Float = 0f): List<Landmark> {
        val l = MutableList(478) { Landmark(0f, 0f, 0f) }
        l[LandmarkIndices.RIGHT_EYE_OUTER] = Landmark(0.20f, 0.40f, 0f)
        l[LandmarkIndices.RIGHT_EYE_INNER] = Landmark(0.40f, 0.40f, 0f)
        l[LandmarkIndices.RIGHT_IRIS_CENTER] = Landmark(0.30f + irisDx, 0.40f + irisDy, 0f)
        l[LandmarkIndices.LEFT_EYE_INNER] = Landmark(0.60f, 0.40f, 0f)
        l[LandmarkIndices.LEFT_EYE_OUTER] = Landmark(0.80f, 0.40f, 0f)
        l[LandmarkIndices.LEFT_IRIS_CENTER] = Landmark(0.70f + irisDx, 0.40f + irisDy, 0f)
        return l
    }

    private fun calibrated(): GazeAnalyzer {
        val g = GazeAnalyzer(HeadPoseConfig(calibrationFrames = 5), GazeConfig())
        repeat(5) { g.analyze(face(), w, h, forwardHead, eyesOpen = true) }
        return g
    }

    @Test
    fun calibratingUntilTheBaselineIsLearned() {
        val g = GazeAnalyzer(HeadPoseConfig(calibrationFrames = 5), GazeConfig())
        repeat(5) { assertEquals(HeadDirection.CALIBRATING, g.analyze(face(), w, h, forwardHead, true).direction) }
        assertEquals(HeadDirection.FORWARD, g.analyze(face(), w, h, forwardHead, true).direction)
    }

    @Test
    fun centredPupilsLookForward() {
        val e = calibrated().analyze(face(), w, h, forwardHead, true)
        assertEquals(HeadDirection.FORWARD, e.direction)
        assertEquals(0f, e.eyeYawDeg, 0.01f)
    }

    @Test
    fun pupilsTowardImageRightMeanTheDriversLeft() {
        val e = calibrated().analyze(face(irisDx = 0.06f), w, h, forwardHead, true)
        assertEquals(21f, e.eyeYawDeg, 0.5f) // 0.6 of the half width x 35 deg
        assertEquals(HeadDirection.LEFT, e.direction)
    }

    @Test
    fun pupilsTowardImageLeftMeanTheDriversRight() {
        assertEquals(HeadDirection.RIGHT, calibrated().analyze(face(irisDx = -0.06f), w, h, forwardHead, true).direction)
    }

    @Test
    fun smallPupilMovementsAreNotAGlance() {
        assertEquals(HeadDirection.FORWARD, calibrated().analyze(face(irisDx = 0.02f), w, h, forwardHead, true).direction)
    }

    @Test
    fun pupilsLoweredMeanLookingDown() {
        assertEquals(HeadDirection.DOWN, calibrated().analyze(face(irisDy = 0.05f), w, h, forwardHead, true).direction)
    }

    @Test
    fun headTurnedLeftWithEyesBackOnTheRoadStillLooksForward() {
        val headLeft = HeadPose(20f, 0f, HeadDirection.LEFT)
        val e = calibrated().analyze(face(irisDx = -0.06f), w, h, headLeft, true)
        assertEquals(HeadDirection.FORWARD, e.direction) // 20 - 21 = -1 degree overall
    }

    @Test
    fun closedEyesUseTheHeadPoseOnly() {
        val e = calibrated().analyze(face(irisDx = 0.06f), w, h, forwardHead, eyesOpen = false)
        assertEquals(HeadDirection.FORWARD, e.direction)
    }

    @Test
    fun headStillCalibratingMeansGazeCalibrating() {
        val g = calibrated()
        val e = g.analyze(face(), w, h, HeadPose(0f, 0f, HeadDirection.CALIBRATING), true)
        assertEquals(HeadDirection.CALIBRATING, e.direction)
    }

    @Test
    fun recalibrateRelearnsTheBaseline() {
        val g = calibrated()
        g.recalibrate()
        repeat(5) { g.analyze(face(irisDx = 0.06f), w, h, forwardHead, true) } // new neutral is off-centre
        assertEquals(HeadDirection.FORWARD, g.analyze(face(irisDx = 0.06f), w, h, forwardHead, true).direction)
    }
}
