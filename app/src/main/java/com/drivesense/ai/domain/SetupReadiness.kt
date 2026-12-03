package com.drivesense.ai.domain

import com.drivesense.ai.ai.LandmarkIndices
import com.drivesense.ai.domain.model.DetectionQuality
import com.drivesense.ai.domain.model.FaceAnalysis

/** The five things that make a session worth running, judged from the live frame. */
data class SetupCheck(
    val faceFound: Boolean,
    val lightingOk: Boolean,
    val distanceOk: Boolean,
    val centered: Boolean,
    val inFrame: Boolean,
) {
    val ready: Boolean get() = faceFound && lightingOk && distanceOk && centered && inFrame

    /** What to fix first, in the order that matters, or null when everything is fine. */
    val hint: String?
        get() = when {
            !faceFound -> "Face the screen so the camera can see you."
            !lightingOk -> "Light your face evenly and keep windows or bright lights out of the background."
            !distanceOk -> "Move the phone closer, about an arm's length from your face."
            !inFrame -> "Keep your whole face inside the picture."
            !centered -> "Aim the phone so your face sits in the oval."
            else -> null
        }
}

object SetupReadiness {
    const val CENTER_X_MIN = 0.30f
    const val CENTER_X_MAX = 0.70f
    const val CENTER_Y_MIN = 0.25f
    const val CENTER_Y_MAX = 0.70f

    fun check(face: FaceAnalysis?): SetupCheck {
        if (face == null || !face.faceDetected) {
            // With no face, only the lighting reading (if any) says something useful.
            return SetupCheck(
                faceFound = false,
                lightingOk = face == null || (face.quality != DetectionQuality.LOW_LIGHT && face.quality != DetectionQuality.TOO_BRIGHT),
                distanceOk = false,
                centered = false,
                inFrame = false,
            )
        }
        val nose = face.landmarks.getOrNull(LandmarkIndices.NOSE_TIP)
        return SetupCheck(
            faceFound = true,
            lightingOk = face.quality != DetectionQuality.LOW_LIGHT && face.quality != DetectionQuality.TOO_BRIGHT,
            distanceOk = face.quality != DetectionQuality.FACE_TOO_SMALL,
            centered = nose != null && nose.x in CENTER_X_MIN..CENTER_X_MAX && nose.y in CENTER_Y_MIN..CENTER_Y_MAX,
            inFrame = face.faceFullyInFrame,
        )
    }
}
