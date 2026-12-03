package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.BehaviorConfig
import com.drivesense.ai.domain.model.DistractionLevel
import com.drivesense.ai.domain.model.DriverAssessment
import com.drivesense.ai.domain.model.DriverStatus
import com.drivesense.ai.domain.model.DrowsinessLevel
import com.drivesense.ai.domain.model.FaceAnalysis
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType

/**
 * Feeds per-frame [FaceAnalysis] through the temporal detectors, classifies the driver state and produces the
 * risk assessment plus any newly raised [SafetyEvent]s. Single-threaded: call only from the analysis thread.
 */
class DriverBehaviorEngine(
    private val config: BehaviorConfig = BehaviorConfig(),
    private val wallClockMs: () -> Long = System::currentTimeMillis,
) {
    private val drowsiness = DrowsinessDetector(config.drowsiness)
    private val yawning = YawnEventTracker(config.yawn)
    private val distraction = DistractionDetector(config.distraction)
    private val risk = DriverRiskAnalyzer(config)
    private var lastTs = -1L

    fun update(face: FaceAnalysis): DriverAssessment {
        val ts = face.timestampMs
        // Cap dt so a stall or paused camera does not count as seconds of closed eyes.
        val dt = if (lastTs < 0) 0L else (ts - lastTs).coerceIn(0L, MAX_FRAME_GAP_MS)
        lastTs = ts

        val d = drowsiness.update(ts, dt, face.eyes)
        val y = yawning.update(ts, face.mouth)
        val s = distraction.update(ts, face.gaze?.direction ?: face.head?.direction)
        val r = risk.update(dt, d, y, s)

        val now = wallClockMs()
        val events = buildList {
            if (d.newEvent) {
                val level = if (r.level < RiskLevel.WARNING) RiskLevel.WARNING else r.level
                add(SafetyEvent(SafetyEventType.DROWSINESS, level, now, "Signs of drowsiness: prolonged or repeated eye closure"))
            }
            if (s.newDistractionEvent) {
                val level = if (r.level < RiskLevel.WARNING) RiskLevel.WARNING else r.level
                add(SafetyEvent(SafetyEventType.DISTRACTION, level, now, "Looking away from the road for %.1f s".format(s.lookingAwayMs / 1000f)))
            }
            if (y.newEvent) {
                add(SafetyEvent(SafetyEventType.YAWNING, maxOf(r.level, RiskLevel.ATTENTION), now, "Estimated yawning event"))
            }
            if (s.newFaceLostEvent) {
                add(SafetyEvent(SafetyEventType.FACE_NOT_VISIBLE, RiskLevel.ATTENTION, now, "Face not visible to the camera"))
            }
        }

        val status = when {
            s.faceNotVisible -> DriverStatus.FACE_NOT_VISIBLE
            d.level == DrowsinessLevel.HIGH -> DriverStatus.DROWSY
            s.level >= DistractionLevel.SUSTAINED -> DriverStatus.DISTRACTED
            y.isYawning -> DriverStatus.YAWNING
            else -> DriverStatus.ATTENTIVE
        }
        return DriverAssessment(status, r, d, y, s, events)
    }

    private companion object {
        const val MAX_FRAME_GAP_MS = 500L
    }
}
