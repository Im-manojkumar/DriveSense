package com.drivesense.ai.alerts

import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType

object AlertMessages {
    const val BREAK = "You seem very tired. Please take a break at the next safe place."
    const val TEST = "This is a test of the DriveSense AI voice alert."

    fun spokenFor(event: SafetyEvent): String = when (event.type) {
        SafetyEventType.DROWSINESS -> "Warning! Signs of driver drowsiness detected."
        SafetyEventType.DISTRACTION -> "Please keep your eyes on the road."
        SafetyEventType.YAWNING -> "Please pay attention to driving."
        SafetyEventType.FACE_NOT_VISIBLE -> "Please keep your face visible to the camera."
    }

    fun titleFor(type: SafetyEventType): String = when (type) {
        SafetyEventType.DROWSINESS -> "Drowsiness warning"
        SafetyEventType.DISTRACTION -> "Distraction warning"
        SafetyEventType.YAWNING -> "Estimated yawning"
        SafetyEventType.FACE_NOT_VISIBLE -> "Face not visible"
    }
}
