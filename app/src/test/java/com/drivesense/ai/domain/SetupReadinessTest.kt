package com.drivesense.ai.domain

import com.drivesense.ai.ai.LandmarkIndices
import com.drivesense.ai.domain.model.DetectionQuality
import com.drivesense.ai.domain.model.FaceAnalysis
import com.drivesense.ai.domain.model.Landmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupReadinessTest {

    private fun face(
        detected: Boolean = true,
        quality: DetectionQuality = DetectionQuality.GOOD,
        fullyInFrame: Boolean = true,
        noseX: Float = 0.5f,
        noseY: Float = 0.45f,
    ): FaceAnalysis {
        val landmarks = if (detected) MutableList(478) { Landmark(0f, 0f, 0f) }.also { it[LandmarkIndices.NOSE_TIP] = Landmark(noseX, noseY, 0f) } else emptyList()
        return FaceAnalysis(
            timestampMs = 0, faceDetected = detected, faceFullyInFrame = fullyInFrame, landmarks = landmarks,
            eyes = null, mouth = null, head = null, imageWidth = 480, imageHeight = 640, inferenceMs = 10f,
            quality = quality,
        )
    }

    @Test
    fun wellPlacedFaceIsReadyWithNoHint() {
        val c = SetupReadiness.check(face())
        assertTrue(c.ready)
        assertNull(c.hint)
    }

    @Test
    fun noFrameYetMeansFaceNotFound() {
        val c = SetupReadiness.check(null)
        assertFalse(c.faceFound)
        assertFalse(c.ready)
        assertEquals("Face the screen so the camera can see you.", c.hint)
    }

    @Test
    fun noFaceInADarkRoomStillReportsTheLightingProblem() {
        val c = SetupReadiness.check(face(detected = false, quality = DetectionQuality.LOW_LIGHT))
        assertFalse(c.faceFound)
        assertFalse(c.lightingOk)
    }

    @Test
    fun hintsFollowTheOrderThatMatters() {
        assertTrue(SetupReadiness.check(face(quality = DetectionQuality.LOW_LIGHT)).hint!!.startsWith("Light your face"))
        assertTrue(SetupReadiness.check(face(quality = DetectionQuality.FACE_TOO_SMALL)).hint!!.startsWith("Move the phone closer"))
        assertTrue(SetupReadiness.check(face(fullyInFrame = false)).hint!!.startsWith("Keep your whole face"))
        assertTrue(SetupReadiness.check(face(noseX = 0.9f)).hint!!.startsWith("Aim the phone"))
    }

    @Test
    fun faceOffCentreIsNotReady() {
        assertFalse(SetupReadiness.check(face(noseX = 0.15f)).ready)
        assertFalse(SetupReadiness.check(face(noseY = 0.9f)).ready)
        assertTrue(SetupReadiness.check(face(noseX = 0.35f, noseY = 0.3f)).ready)
    }

    @Test
    fun overexposureIsALightingProblemToo() {
        assertFalse(SetupReadiness.check(face(quality = DetectionQuality.TOO_BRIGHT)).lightingOk)
    }
}
