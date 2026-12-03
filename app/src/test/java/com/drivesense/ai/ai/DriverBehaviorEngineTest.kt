package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.DriverAssessment
import com.drivesense.ai.domain.model.DriverStatus
import com.drivesense.ai.domain.model.EyeMetrics
import com.drivesense.ai.domain.model.EyeState
import com.drivesense.ai.domain.model.FaceAnalysis
import com.drivesense.ai.domain.model.HeadDirection
import com.drivesense.ai.domain.model.HeadPose
import com.drivesense.ai.domain.model.MouthMetrics
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverBehaviorEngineTest {

    private var stepMs = 100L
    private val events = mutableListOf<SafetyEvent>()
    private var ts = 0L
    private var closedSince = -1L
    private var mouthOpenSince = -1L
    private val engine = DriverBehaviorEngine(wallClockMs = { 0L })
    private lateinit var last: DriverAssessment

    /** Feeds one frame; closure and mouth-open durations are derived from consecutive calls like the real analyzers. */
    private fun frame(
        faceVisible: Boolean = true,
        eyesClosed: Boolean = false,
        mouthOpen: Boolean = false,
        direction: HeadDirection = HeadDirection.FORWARD,
    ) {
        ts += stepMs
        if (eyesClosed) { if (closedSince < 0) closedSince = ts } else closedSince = -1
        if (mouthOpen) { if (mouthOpenSince < 0) mouthOpenSince = ts } else mouthOpenSince = -1
        val eyes = EyeMetrics(
            leftEar = 0f, rightEar = 0f, ear = if (eyesClosed) 0.1f else 0.3f,
            state = if (eyesClosed) EyeState.CLOSED else EyeState.OPEN,
            closureDurationMs = if (eyesClosed) ts - closedSince else 0L,
            blinkCount = 0, longClosureCount = 0,
        )
        val face = FaceAnalysis(
            timestampMs = ts, faceDetected = faceVisible, faceFullyInFrame = true, landmarks = emptyList(),
            eyes = if (faceVisible) eyes else null,
            mouth = if (faceVisible) MouthMetrics(if (mouthOpen) 0.8f else 0.1f, mouthOpen, if (mouthOpen) ts - mouthOpenSince else 0L) else null,
            head = if (faceVisible) HeadPose(0f, 0f, direction) else null,
            imageWidth = 480, imageHeight = 640, inferenceMs = 10f,
        )
        last = engine.update(face)
        events += last.newEvents
    }

    @Test
    fun normalBlinksNeverRaiseDrowsinessOrRisk() {
        repeat(20) { // a 200 ms blink every 3 s for a minute
            repeat(28) { frame() }
            repeat(2) { frame(eyesClosed = true) }
        }
        assertTrue(events.none { it.type == SafetyEventType.DROWSINESS })
        assertEquals(RiskLevel.SAFE, last.risk.level)
        assertEquals(DriverStatus.ATTENTIVE, last.status)
    }

    @Test
    fun frequentBlinksAtLowFrameRateNeverMoveTheScore() {
        stepMs = 143 // about 7 FPS, as measured on a real phone
        repeat(40) { // a 3-frame blink (about 0.4 s) every 3 s, for 2 minutes
            repeat(18) { frame(); assertEquals(0, last.risk.score) }
            repeat(3) { frame(eyesClosed = true); assertEquals(0, last.risk.score) }
        }
        assertEquals(RiskLevel.SAFE, last.risk.level)
        assertTrue(events.isEmpty())
    }

    @Test
    fun twoSecondEyeClosureRaisesExactlyOneDrowsinessEventAndAtLeastWarning() {
        repeat(30) { frame() }
        repeat(20) { frame(eyesClosed = true) } // 2.0 s
        assertEquals(1, events.count { it.type == SafetyEventType.DROWSINESS })
        assertTrue(last.risk.level >= RiskLevel.WARNING)
        assertEquals(DriverStatus.DROWSY, last.status)
    }

    @Test
    fun briefLookAwayIsIgnoredButSustainedOneIsCountedOnce() {
        repeat(30) { frame() }
        repeat(10) { frame(direction = HeadDirection.LEFT) } // 1.0 s
        repeat(10) { frame() }
        assertTrue(events.none { it.type == SafetyEventType.DISTRACTION })
        assertTrue(last.risk.level <= RiskLevel.ATTENTION)

        repeat(30) { frame(direction = HeadDirection.RIGHT) } // 3.0 s
        assertEquals(1, events.count { it.type == SafetyEventType.DISTRACTION })
        assertTrue(last.risk.level >= RiskLevel.WARNING)
    }

    @Test
    fun sustainedMouthOpeningIsOneEstimatedYawnButTalkingIsNot() {
        repeat(10) { frame() }
        repeat(8) { frame(mouthOpen = true) } // 0.8 s: talking-like
        frame()
        assertTrue(events.none { it.type == SafetyEventType.YAWNING })
        repeat(25) { frame(mouthOpen = true) } // 2.5 s
        assertEquals(1, events.count { it.type == SafetyEventType.YAWNING })
    }

    @Test
    fun missingFaceIsReportedOnceAndIsNotCountedAsEyeClosure() {
        repeat(10) { frame() }
        repeat(70) { frame(faceVisible = false) } // 7 s
        assertEquals(1, events.count { it.type == SafetyEventType.FACE_NOT_VISIBLE })
        assertTrue(events.none { it.type == SafetyEventType.DROWSINESS })
        assertEquals(DriverStatus.FACE_NOT_VISIBLE, last.status)
    }

    @Test
    fun drowsinessPlusDistractionTogetherIsHighRisk() {
        repeat(20) { frame() }
        repeat(25) { frame(eyesClosed = true, direction = HeadDirection.LEFT) }
        assertEquals(RiskLevel.HIGH_RISK, last.risk.level)
        assertTrue(last.risk.score in 0..100)
    }

    @Test
    fun riskScoreDecaysBackToSafeAfterBehaviourStops() {
        repeat(20) { frame() }
        repeat(20) { frame(eyesClosed = true) }
        repeat(700) { frame() } // 70 s attentive, longer than the 60 s window
        assertEquals(RiskLevel.SAFE, last.risk.level)
    }
}
